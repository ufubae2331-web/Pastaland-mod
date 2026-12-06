package net.pastaland.eventos.krampus;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * En la pelea con más de un jugador, quien "muere" no vuelve a la entrada en el acto: queda congelado en un bloque de
 * hielo (no puede moverse ni recibir daño, y el Krampus deja de atacarlo). Si un compañero se queda a su lado tres
 * segundos, lo rompe y lo saca; si nadie llega en quince, el Krampus se lo lleva como siempre.
 */
final class Rescate {

    private Rescate() {
    }

    static final int RESCATE_TICKS = 60;
    static final int ESPERA_TICKS = 300;
    private static final double RADIO = 2.2;
    private static final int GRIETAS_MAX = 10;
    private static final String[] FLECHAS = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};

    private static final class Hielo {
        final Vec3 pos;
        final float yaw;
        final int desde;
        int progreso;
        /** Grietas que hizo él solo agachándose: el rescate arranca con ese adelanto (hasta la mitad). */
        int grietas;
        boolean agachado;
        final Display.BlockDisplay bloque;

        Hielo(Vec3 pos, float yaw, int desde, Display.BlockDisplay bloque) {
            this.pos = pos;
            this.yaw = yaw;
            this.desde = desde;
            this.bloque = bloque;
        }
    }

    private static final Map<UUID, Hielo> HIELO = new HashMap<>();
    /** Barra de cada compañero libre que lo guía hasta el congelado (en la barra de acción taparía las campanas). */
    private static final Map<UUID, net.minecraft.server.level.ServerBossEvent> GUIAS = new HashMap<>();
    /** Para el logro «ángel de la guarda» y el resumen: cuántos compañeros descongeló cada uno. */
    static final Map<UUID, Integer> RESCATES = new HashMap<>();

    static boolean congelado(ServerPlayer j) {
        return HIELO.containsKey(j.getUUID());
    }

    /** Lo congela si hay alguien que pueda rescatarlo. False si no (y entonces se lo lleva el Krampus como siempre). */
    static boolean congelar(ServerPlayer j, int t) {
        ServerLevel l = (ServerLevel) j.level();
        if (HIELO.containsKey(j.getUUID()) || libres(l, j) == 0) return false;
        j.clearFire();
        j.setDeltaMovement(Vec3.ZERO);
        j.hurtMarked = true;
        Display.BlockDisplay b = Piezas.bloque(l, j.position(), Blocks.ICE.defaultBlockState(), new Vector3f(0, 1.05F, 0),
                new Vector3f(1.2F, 2.2F, 1.2F), new Quaternionf(), false);
        Piezas.anadir(l, b);
        HIELO.put(j.getUUID(), new Hielo(j.position(), j.getYRot(), t, b));
        net.pastaland.eventos.PastaLandEventos.LOGGER.info("[Pesadilla] {} quedó congelado (t={})", j.getGameProfile().name(), t);
        efectos(j);
        l.playSound(null, j.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.5F, 0.6F);
        l.playSound(null, j.blockPosition(), SoundEvents.POWDER_SNOW_STEP, SoundSource.PLAYERS, 2F, 0.5F);
        l.sendParticles(ParticleTypes.SNOWFLAKE, j.getX(), j.getY() + 1, j.getZ(), 40, 0.5, 0.9, 0.5, 0.05);
        GestorEvento.titulo(j, Component.literal("❄ ¡Congelado!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                Component.literal("Agachate para agrietar el hielo · un compañero tiene que venir").withStyle(ChatFormatting.GRAY));
        Component aviso = Component.literal("❄ " + j.getGameProfile().name() + " quedó congelado: ¡andá a su lado 3 segundos para sacarlo!")
                .withStyle(ChatFormatting.AQUA);
        for (ServerPlayer p : l.players()) if (p != j) p.sendSystemMessage(GestorEvento.prefijo().append(aviso));
        return true;
    }

    private static void efectos(ServerPlayer j) {
        j.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30, 255, false, false));
        j.addEffect(new MobEffectInstance(MobEffects.MINING_FATIGUE, 30, 255, false, false));
        j.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 30, 255, false, false));
        j.addEffect(new MobEffectInstance(MobEffects.GLOWING, 30, 0, false, false));
    }

    /** Cuántos jugadores siguen en pie (sin congelar) aparte de {@code menos}. */
    private static int libres(ServerLevel l, ServerPlayer menos) {
        int n = 0;
        for (ServerPlayer p : l.players()) {
            if (p != menos && !p.isSpectator() && !p.isCreative() && p.isAlive() && !HIELO.containsKey(p.getUUID())) n++;
        }
        return n;
    }

    /**
     * Cada tick de la pelea. {@code caer} es lo de siempre al "morir" (lo lleva a la entrada), para quien nadie rescata.
     */
    static void tick(ServerLevel l, int t, Consumer<ServerPlayer> caer) {
        if (HIELO.isEmpty()) {
            if (!GUIAS.isEmpty()) quitarGuias();
            return;
        }
        MinecraftServer srv = l.getServer();
        boolean nadieLibre = libres(l, null) == 0;
        for (Iterator<Map.Entry<UUID, Hielo>> it = HIELO.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Hielo> e = it.next();
            Hielo h = e.getValue();
            ServerPlayer j = srv.getPlayerList().getPlayer(e.getKey());
            if (j == null || j.level() != l) {
                // Se desconectó o salió: el hielo se va con él.
                Piezas.quitar(h.bloque);
                it.remove();
                continue;
            }
            if (t % 10 == 0) efectos(j);
            if (j.position().distanceToSqr(h.pos) > 0.25) j.teleportTo(h.pos.x, h.pos.y, h.pos.z);
            j.setDeltaMovement(Vec3.ZERO);
            if (t % 4 == 0) l.sendParticles(ParticleTypes.SNOWFLAKE, h.pos.x, h.pos.y + 1, h.pos.z, 3, 0.4, 0.8, 0.4, 0.01);
            // Agacharse (cada vez que aprieta) agrieta el hielo desde dentro.
            boolean ag = j.isShiftKeyDown();
            if (ag && !h.agachado && h.grietas < GRIETAS_MAX) {
                h.grietas++;
                l.playSound(null, j.blockPosition(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 0.8F, 1.2F + h.grietas * 0.05F);
                l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), h.pos.x, h.pos.y + 1, h.pos.z, 6, 0.4, 0.7, 0.4, 0.05);
                if (h.grietas == GRIETAS_MAX) j.displayClientMessage(Component.literal("❄ El hielo está muy agrietado: ¡un compañero lo rompe en un momento!").withStyle(ChatFormatting.AQUA), true);
            }
            h.agachado = ag;
            int base = h.grietas * (RESCATE_TICKS / 2) / GRIETAS_MAX;
            if (h.progreso < base) h.progreso = base;
            // ¿Hay un compañero al lado?
            ServerPlayer cerca = null;
            for (ServerPlayer p : l.players()) {
                if (p == j || p.isSpectator() || HIELO.containsKey(p.getUUID()) || !p.isAlive()) continue;
                if (p.position().distanceToSqr(h.pos) <= RADIO * RADIO) {
                    cerca = p;
                    break;
                }
            }
            // Se acaba el tiempo (con un margen si justo lo están sacando) o ya no queda nadie en pie.
            if ((t - h.desde >= ESPERA_TICKS && (cerca == null || h.progreso == 0)) || t - h.desde >= ESPERA_TICKS + RESCATE_TICKS || nadieLibre) {
                it.remove();
                soltar(l, j, h);
                net.pastaland.eventos.PastaLandEventos.LOGGER.info("[Pesadilla] {} no fue rescatado a tiempo", j.getGameProfile().name());
                caer.accept(j);
                continue;
            }
            if (cerca != null) {
                h.progreso++;
                if (t % 5 == 0) l.playSound(null, j.blockPosition(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 1F, 0.8F + h.progreso / (float) RESCATE_TICKS);
                String barra = barra(h.progreso);
                cerca.displayClientMessage(Component.literal("❄ Descongelando a " + j.getGameProfile().name() + "  " + barra).withStyle(ChatFormatting.AQUA), true);
                j.displayClientMessage(Component.literal("❄ " + cerca.getGameProfile().name() + " te está sacando  " + barra).withStyle(ChatFormatting.AQUA), true);
                if (h.progreso >= RESCATE_TICKS) {
                    it.remove();
                    soltar(l, j, h);
                    RESCATES.merge(cerca.getUUID(), 1, Integer::sum);
                    net.pastaland.eventos.PastaLandEventos.LOGGER.info("[Pesadilla] {} descongeló a {}", cerca.getGameProfile().name(), j.getGameProfile().name());
                    j.setHealth(Math.max(6F, j.getMaxHealth() * 0.5F));
                    j.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 4, false, false));
                    l.playSound(null, j.blockPosition(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 2F, 1.2F);
                    l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.ICE.defaultBlockState()), h.pos.x, h.pos.y + 1, h.pos.z, 80, 0.5, 0.9, 0.5, 0.2);
                    Component msg = Component.literal("🤝 " + cerca.getGameProfile().name() + " descongeló a " + j.getGameProfile().name()).withStyle(ChatFormatting.GREEN);
                    for (ServerPlayer p : l.players()) p.displayClientMessage(msg, true);
                    Logros.dar(srv, cerca, Logros.ANGEL);
                }
                continue;
            }
            h.progreso = Math.max(base, h.progreso - 2);
            int quedan = Math.max(0, (ESPERA_TICKS - (t - h.desde)) / 20);
            if (t % 10 == 0) {
                // Quién viene: el compañero libre más cercano, con distancia y hacia dónde mirar.
                ServerPlayer viene = null;
                double mejor = Double.MAX_VALUE;
                for (ServerPlayer p : l.players()) {
                    if (p == j || p.isSpectator() || p.isCreative() || HIELO.containsKey(p.getUUID()) || !p.isAlive()) continue;
                    double d = p.position().distanceToSqr(h.pos);
                    if (d < mejor) {
                        mejor = d;
                        viene = p;
                    }
                }
                String quien = viene == null ? "" : " · " + viene.getGameProfile().name() + " a " + Math.round(Math.sqrt(mejor)) + " m " + flecha(j, viene.position());
                String grietas = h.grietas >= GRIETAS_MAX ? " · hielo agrietado ✔" : " · agachate: " + barra(h.grietas * RESCATE_TICKS / GRIETAS_MAX);
                j.displayClientMessage(Component.literal("❄ " + quedan + " s" + quien + grietas).withStyle(ChatFormatting.AQUA), true);
            }
        }
        guiar(l, t);
    }

    /** A los que están libres y lejos, una flecha hacia el congelado más cercano. */
    private static void guiar(ServerLevel l, int t) {
        if (t % 5 != 0) return;
        java.util.Set<UUID> activos = new java.util.HashSet<>();
        for (ServerPlayer p : l.players()) {
            if (p.isSpectator() || HIELO.containsKey(p.getUUID()) || !p.isAlive()) continue;
            Map.Entry<UUID, Hielo> cerca = null;
            double mejor = Double.MAX_VALUE;
            for (Map.Entry<UUID, Hielo> e : HIELO.entrySet()) {
                double d = p.position().distanceToSqr(e.getValue().pos);
                if (d < mejor) {
                    mejor = d;
                    cerca = e;
                }
            }
            if (cerca == null) continue;
            ServerPlayer f = l.getServer().getPlayerList().getPlayer(cerca.getKey());
            if (f == null) continue;
            int pasado = t - cerca.getValue().desde;
            int quedan = Math.max(0, (ESPERA_TICKS - pasado) / 20);
            String donde = mejor <= RADIO * RADIO ? "¡quedate a su lado!" : Math.round(Math.sqrt(mejor)) + " m " + flecha(p, cerca.getValue().pos);
            net.minecraft.server.level.ServerBossEvent b = GUIAS.computeIfAbsent(p.getUUID(), u -> {
                var nb = new net.minecraft.server.level.ServerBossEvent(Component.empty(), net.minecraft.world.BossEvent.BossBarColor.BLUE,
                        net.minecraft.world.BossEvent.BossBarOverlay.NOTCHED_10);
                nb.addPlayer(p);
                return nb;
            });
            b.setName(Component.literal("❄ " + f.getGameProfile().name() + " congelado · " + donde + " · " + quedan + " s").withStyle(ChatFormatting.AQUA));
            b.setProgress(Math.max(0F, Math.min(1F, 1F - pasado / (float) ESPERA_TICKS)));
            activos.add(p.getUUID());
        }
        GUIAS.entrySet().removeIf(e -> {
            if (activos.contains(e.getKey())) return false;
            e.getValue().removeAllPlayers();
            return true;
        });
    }

    private static void quitarGuias() {
        for (var b : GUIAS.values()) b.removeAllPlayers();
        GUIAS.clear();
    }

    /** Flecha hacia {@code destino} según hacia dónde mira {@code j} (↑ = de frente). */
    private static String flecha(ServerPlayer j, Vec3 destino) {
        Vec3 d = destino.subtract(j.position());
        float rumbo = (float) (net.minecraft.util.Mth.atan2(d.z, d.x) * net.minecraft.util.Mth.RAD_TO_DEG) - 90F;
        float dif = net.minecraft.util.Mth.wrapDegrees(rumbo - j.getYRot());
        return FLECHAS[Math.floorMod(Math.round(dif / 45F), 8)];
    }

    private static String barra(int p) {
        int n = Math.min(10, p * 10 / RESCATE_TICKS);
        return "▮".repeat(n) + "▯".repeat(10 - n);
    }

    private static void soltar(ServerLevel l, ServerPlayer j, Hielo h) {
        Piezas.quitar(h.bloque);
        j.removeEffect(MobEffects.SLOWNESS);
        j.removeEffect(MobEffects.MINING_FATIGUE);
        j.removeEffect(MobEffects.WEAKNESS);
        j.removeEffect(MobEffects.GLOWING);
    }

    /** Suelta a uno (salió de la guarida, terminó la pesadilla...). */
    static void soltar(ServerPlayer j) {
        Hielo h = HIELO.remove(j.getUUID());
        if (h != null) soltar((ServerLevel) j.level(), j, h);
    }

    static void quitarTodo(MinecraftServer srv) {
        for (Map.Entry<UUID, Hielo> e : HIELO.entrySet()) {
            Piezas.quitar(e.getValue().bloque);
            ServerPlayer j = srv != null ? srv.getPlayerList().getPlayer(e.getKey()) : null;
            if (j != null) soltar((ServerLevel) j.level(), j, e.getValue());
        }
        HIELO.clear();
        quitarGuias();
    }

    static void reiniciar() {
        RESCATES.clear();
    }
}
