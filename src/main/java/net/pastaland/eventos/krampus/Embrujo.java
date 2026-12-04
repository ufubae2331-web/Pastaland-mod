package net.pastaland.eventos.krampus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Lo que hace que la casa de la esfera dé miedo además de los sustos: el Krampus rondando por fuera
 * (se le ve por las ventanas), puertas que se cierran solas, pasos en el piso de arriba, risas detrás
 * de las paredes, luces que parpadean y el ambiente sonoro en bucle.
 */
final class Embrujo {

    private Embrujo() {
    }

    /** Recorrido del merodeador alrededor de la casa (y = suelo del jardín). */
    private static final Vec3[] RONDA = {
            new Vec3(-13.5, 65, -5.5), new Vec3(14.2, 65, -5.5), new Vec3(14.2, 65, 4.5), new Vec3(10.5, 65, 5.5),
            new Vec3(10.5, 65, 15.5), new Vec3(-13.5, 65, 15.5)};   // rodea la torre y pasa entre la casa y el cobertizo
    private static final BlockPos[] PUERTAS = {new BlockPos(0, 66, 0), new BlockPos(12, Escenarios.SUELO + 2, 9)};
    private static final float VELOCIDAD = 0.065F;

    private static Modelo merodeador;
    private static final net.minecraft.core.particles.DustParticleOptions OJOS = new net.minecraft.core.particles.DustParticleOptions(0xFF1E00, 0.9F);
    private static double recorrido;      // distancia recorrida sobre el perímetro
    private static int pausaHasta;
    private static int vuelveEn;          // tick en que vuelve a aparecer
    private static int proximaPausa;
    private static int proximoPaso;
    private static int visibleHasta;

    private static int parpadeoHasta = -1;

    private record Pendiente(int cuando, Vec3 donde, SoundEvent s, float vol, float tono) {
    }

    private static final List<Pendiente> PENDIENTES = new ArrayList<>();
    private static final List<int[]> CERRAR = new ArrayList<>();   // {puerta, tick}
    private static final Map<UUID, Integer> AMBIENTE = new HashMap<>();

    // -------------------------------------------------------------------------------------------------

    static void tick(ServerLevel l, int t) {
        tickMerodeador(l, t);
        PENDIENTES.removeIf(p -> {
            if (t < p.cuando()) return false;
            Sonidos.en(l, p.donde(), p.s(), p.vol(), p.tono());
            return true;
        });
        CERRAR.removeIf(c -> {
            if (t < c[1]) return false;
            puerta(l, PUERTAS[c[0]], false);
            Vec3 p = Vec3.atCenterOf(PUERTAS[c[0]]);
            Sonidos.en(l, p, Sonidos.PORTAZO, 1.6F, 0.9F + l.getRandom().nextFloat() * 0.2F);
            l.sendParticles(ParticleTypes.SNOWFLAKE, p.x, p.y + 0.5, p.z, 12, 0.4, 0.6, 0.4, 0.02);
            return true;
        });
        if (parpadeoHasta >= 0) {
            if (t >= parpadeoHasta) {
                luces(l, true);
                parpadeoHasta = -1;
            } else if (t % 2 == 0) {
                luces(l, l.getRandom().nextFloat() < 0.45F);
            }
        }
        // Algo raro cada ~10 s cerca de alguien.
        if (t % 200 == 100 && !l.players().isEmpty()) {
            ServerPlayer j = l.players().get(l.getRandom().nextInt(l.players().size()));
            switch (l.getRandom().nextInt(5)) {
                case 0 -> pasosArriba(l, j, t);
                case 1 -> portazo(l, j, t);
                case 2 -> trasLaPared(l, j, t, Sonidos.RISA);
                case 3 -> trasLaPared(l, j, t, Sonidos.SUSURRO);
                default -> Sonidos.en(l, detras(j, 6), Sonidos.CADENAS, 0.8F, 0.8F);
            }
        }
    }

    /** Ambiente sonoro de la esfera en bucle para quien esté dentro; se corta al salir. */
    static void ambiente(MinecraftServer srv, ServerLevel esfera, int t) {
        if (esfera != null) {
            for (ServerPlayer j : esfera.players()) {
                Integer prox = AMBIENTE.get(j.getUUID());
                if (prox == null || t >= prox) {
                    Sonidos.para(j, Sonidos.AMBIENTE, SoundSource.AMBIENT, 0.9F);
                    AMBIENTE.put(j.getUUID(), t + Sonidos.AMBIENTE_TICKS);
                }
            }
        }
        AMBIENTE.entrySet().removeIf(e -> {
            ServerPlayer j = srv.getPlayerList().getPlayer(e.getKey());
            if (j != null && esfera != null && j.level() == esfera) return false;
            if (j != null) Sonidos.parar(j, Sonidos.AMBIENTE);
            return true;
        });
    }

    static void quitar(MinecraftServer srv) {
        if (merodeador != null) merodeador.quitar();
        merodeador = null;
        PENDIENTES.clear();
        // Cerrar las puertas que iban a dar un portazo: si no, se quedarían abiertas para siempre en el mundo.
        ServerLevel esfera = srv.getLevel(Pesadilla.ESFERA);
        if (esfera != null) for (int[] c : CERRAR) puerta(esfera, PUERTAS[c[0]], false);
        CERRAR.clear();
        parpadeoHasta = -1;
        for (UUID u : AMBIENTE.keySet()) {
            ServerPlayer j = srv.getPlayerList().getPlayer(u);
            if (j != null) Sonidos.parar(j, Sonidos.AMBIENTE);
        }
        AMBIENTE.clear();
        vuelveEn = 0;
        visibleHasta = 0;
    }

    /** Las luces parpadean {@code ticks} y luego se quedan encendidas (aviso de que viene un susto). */
    static void parpadear(ServerLevel l, int t, int ticks) {
        parpadeoHasta = t + ticks;
        Sonidos.en(l, Escenarios.ARBOL, Sonidos.SUSURRO, 0.6F, 0.7F);
    }

    // -------------------------------------------------------------------------------------------------

    private static void tickMerodeador(ServerLevel l, int t) {
        if (merodeador == null) {
            if (t < vuelveEn || l.players().isEmpty()) return;
            recorrido = l.getRandom().nextDouble() * perimetro();
            merodeador = Modelo.crearMovil(l, punto(recorrido), 0F, 0.75F);
            visibleHasta = t + 20 * (35 + l.getRandom().nextInt(20));
            proximaPausa = t + 60 + l.getRandom().nextInt(120);
            pausaHasta = 0;
            return;
        }
        Vec3 pos = punto(recorrido);
        ServerPlayer cerca = null;
        double dist = 1e9;
        for (ServerPlayer j : l.players()) {
            if (j.isSpectator()) continue;
            double d = j.position().distanceTo(pos);
            if (d < dist) {
                dist = d;
                cerca = j;
            }
        }
        // Si alguien se acerca demasiado, o ya ha rondado bastante, desaparece con una risa.
        if (dist < 7 || t >= visibleHasta) {
            if (dist < 7) {
                Sonidos.en(l, pos, Sonidos.RISA, 1.4F, 0.85F);
                l.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1.2, pos.z, 40, 0.5, 1, 0.5, 0.03);
            }
            merodeador.quitar();
            merodeador = null;
            vuelveEn = t + 20 * (25 + l.getRandom().nextInt(20));
            return;
        }
        boolean parado = t < pausaHasta;
        if (!parado && t >= proximaPausa && cerca != null && dist < 18) {
            // Se para a mirar por la ventana hacia quien esté dentro.
            pausaHasta = t + 50 + l.getRandom().nextInt(40);
            proximaPausa = pausaHasta + 100 + l.getRandom().nextInt(140);
            Sonidos.en(l, pos, Sonidos.RESPIRACION, 1.0F, 0.8F);
            parado = true;
            merodeador.ojosBrillantes(true, 0xFF1A1A); // mientras mira, sus ojos se ven a través de la ventana
        } else if (!parado && t == pausaHasta) {
            merodeador.ojosBrillantes(false, 0);
        }
        // Dos chispas rojas en los ojos: de noche se le distingue la mirada desde lejos.
        if (t % 4 == 0) {
            Vec3 ojos = merodeador.punto("cabeza", 0, 0.42F, 0.36F);
            l.sendParticles(OJOS, ojos.x, ojos.y, ojos.z, 2, 0.08, 0.02, 0.08, 0);
        }
        if (t % 2 != 0) return;
        if (parado) {
            float yaw = merodeador.yaw();
            if (cerca != null) {
                Vec3 d = cerca.position().subtract(pos);
                yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
            }
            merodeador.ponerYaw(yaw);
            Modelo.Pose p = Animaciones.acechar(t);
            if ((t / 2) % 9 == 0) Animaciones.tic(p, (t / 18) % 2 == 0 ? 1 : -1);
            merodeador.aplicar(p, 3);
        } else {
            recorrido = (recorrido + VELOCIDAD * 2) % perimetro();
            Vec3 nueva = punto(recorrido);
            Vec3 d = nueva.subtract(pos);
            float yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
            merodeador.mover(nueva, yaw, 2);
            merodeador.aplicar(Animaciones.caminar(t, 0.7F), 2);
            if (t >= proximoPaso) {
                proximoPaso = t + 16;
                Sonidos.en(l, nueva, Sonidos.PASO, 0.7F, 0.8F);
            }
        }
    }

    private static double perimetro() {
        double s = 0;
        for (int i = 0; i < RONDA.length; i++) s += RONDA[i].distanceTo(RONDA[(i + 1) % RONDA.length]);
        return s;
    }

    private static Vec3 punto(double s) {
        for (int i = 0; i < RONDA.length; i++) {
            Vec3 a = RONDA[i], b = RONDA[(i + 1) % RONDA.length];
            double lado = a.distanceTo(b);
            if (s <= lado) return a.lerp(b, s / lado);
            s -= lado;
        }
        return RONDA[0];
    }

    // -------------------------------------------------------------------------------------------------

    private static void pasosArriba(ServerLevel l, ServerPlayer j, int t) {
        Vec3 dir = Vec3.directionFromRotation(0, l.getRandom().nextFloat() * 360F);
        Vec3 desde = j.position().add(dir.scale(-3)).add(0, 4.5, 0);
        for (int k = 0; k < 5; k++) {
            PENDIENTES.add(new Pendiente(t + k * 9, desde.add(dir.scale(k * 1.4)), Sonidos.PASO, 1.0F, 0.75F));
        }
    }

    private static void portazo(ServerLevel l, ServerPlayer j, int t) {
        int mejor = -1;
        double dist = 24;
        for (int i = 0; i < PUERTAS.length; i++) {
            double d = Vec3.atCenterOf(PUERTAS[i]).distanceTo(j.position());
            if (d < dist && d > 2.5) {
                dist = d;
                mejor = i;
            }
        }
        if (mejor < 0) {
            trasLaPared(l, j, t, Sonidos.RISA);
            return;
        }
        puerta(l, PUERTAS[mejor], true);
        CERRAR.add(new int[]{mejor, t + 14 + l.getRandom().nextInt(10)});
    }

    private static void trasLaPared(ServerLevel l, ServerPlayer j, int t, SoundEvent s) {
        Sonidos.en(l, detras(j, 5), s, 0.9F, 0.85F + l.getRandom().nextFloat() * 0.2F);
    }

    private static Vec3 detras(ServerPlayer j, double d) {
        float yaw = j.getYRot() + 180F + (j.getRandom().nextFloat() - 0.5F) * 90F;
        return j.position().add(Vec3.directionFromRotation(0, yaw).scale(d)).add(0, 1, 0);
    }

    private static void puerta(ServerLevel l, BlockPos p, boolean abrir) {
        BlockState s = l.getBlockState(p);
        if (s.getBlock() instanceof DoorBlock d && d.isOpen(s) != abrir) {
            l.setBlock(p, s.setValue(BlockStateProperties.OPEN, abrir), 10);
            BlockPos arriba = p.above();
            BlockState s2 = l.getBlockState(arriba);
            if (s2.getBlock() instanceof DoorBlock) l.setBlock(arriba, s2.setValue(BlockStateProperties.OPEN, abrir), 10);
            if (abrir) Sonidos.en(l, Vec3.atCenterOf(p), net.minecraft.sounds.SoundEvents.WOODEN_DOOR_OPEN, 0.8F, 0.6F);
        }
    }

    private static void luces(ServerLevel l, boolean on) {
        for (BlockPos p : Escenarios.LAMPARAS) {
            BlockState s = l.getBlockState(p);
            if (s.hasProperty(BlockStateProperties.LIT)) l.setBlock(p, s.setValue(BlockStateProperties.LIT, on), 2);
        }
    }
}
