package net.pastaland.eventos.krampus;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Lo que pasa en la casa además de los sustos al azar:
 * <ul>
 *   <li>Un susto propio de cada escondite al coger su campana (sótano, torre, desván, fuera).</li>
 *   <li>La persecución: con la cuarta campana el Krampus entra en la casa y hay que llegar al árbol en 20 s.</li>
 *   <li>El diario de Tomi y Lucía: cada campana encontrada desvela una página; la última está en el altar.</li>
 * </ul>
 */
final class SustosCasa {

    private SustosCasa() {
    }

    private static final DustParticleOptions OJOS = new DustParticleOptions(0xFF1010, 0.9F);

    // =================================================================================================
    //  Sustos de cada escondite
    // =================================================================================================

    /**
     * Susto propio del sitio donde estaba la campana. Devuelve true si no hay uno especial (y toca el susto de
     * siempre: el Krampus asomándose).
     */
    static boolean alCoger(ServerLevel l, ServerPlayer j, Vec3 p) {
        boolean torre = p.x >= 8 && p.x <= 12.9 && p.z >= -2 && p.z <= 2.9;
        if (p.y < 64) {
            // Sótano: la trampilla se cierra de golpe, cadenas y dos ojos rojos en el nido.
            BlockPos tr = new BlockPos(3, 65, 8);
            BlockState s = l.getBlockState(tr);
            if (s.hasProperty(BlockStateProperties.OPEN)) l.setBlock(tr, s.setValue(BlockStateProperties.OPEN, false), 2);
            l.playSound(null, tr, SoundEvents.WOODEN_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 2F, 0.5F);
            Sonidos.en(l, new Vec3(-6, 61, 10), Sonidos.CADENAS, 1.6F, 0.7F);
            Sonidos.en(l, new Vec3(-6, 61, 10), Sonidos.RESPIRACION, 1.4F, 0.8F);
            j.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 70, 0, false, false));
            ojos.add(new double[]{-6.2, 61.6, 10.5, 60});
            return false;
        }
        if (torre) {
            // Torre: un rayo cae en el pararrayos, la torre tiembla y el viento aúlla.
            rayoTorre(l);
            l.playSound(null, BlockPos.containing(p), SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, 1.2F, 0.5F);
            j.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 15, 0, false, false));
            Sonidos.para(j, Sonidos.RISA, SoundSource.HOSTILE, 0.8F, 0.7F);
            return false;
        }
        if (p.y >= 76) {
            // Desván: la cuna se mece sola cada vez más fuerte y suena la cajita, muy lenta.
            AdornosCasa.sacudirCuna(120);
            Sonidos.en(l, new Vec3(-4.5, 77, 2.5), Sonidos.CAJITA, 1.2F, 0.5F);
            Sonidos.en(l, new Vec3(-4.5, 77, 2.5), Sonidos.SUSURRO, 1F, 1.2F);
            l.sendParticles(ParticleTypes.SOUL, -4.5, 77, 2.5, 8, 0.3, 0.3, 0.3, 0.02);
            return false;
        }
        return true;
    }

    /** Un rayo de verdad (solo visual) en el pararrayos de la torre, con trueno. */
    static void rayoTorre(ServerLevel l) {
        if (l.getGameTime() - ultimoRayo < 40) return;
        ultimoRayo = l.getGameTime();
        LightningBolt b = EntityType.LIGHTNING_BOLT.create(l, EntitySpawnReason.TRIGGERED);
        if (b == null) return;
        b.snapTo(10.5, 90, 0.5);
        b.setVisualOnly(true);
        l.addFreshEntity(b);
        l.playSound(null, new BlockPos(10, 88, 0), SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 6F, 0.8F);
        l.sendParticles(ParticleTypes.ELECTRIC_SPARK, 10.5, 89, 0.5, 40, 0.4, 1.5, 0.4, 0.2);
    }

    private static long ultimoRayo = -100;
    /** Ojos rojos que brillan un rato: {x, y, z, ticks que quedan}. */
    private static final java.util.List<double[]> ojos = new java.util.ArrayList<>();

    static void tick(ServerLevel l, int t) {
        if (t % 3 == 0) {
            ojos.removeIf(o -> {
                l.sendParticles(OJOS, o[0] - 0.15, o[1], o[2], 1, 0, 0, 0, 0);
                l.sendParticles(OJOS, o[0] + 0.15, o[1], o[2], 1, 0, 0, 0, 0);
                o[3] -= 3;
                return o[3] <= 0;
            });
        }
    }

    // =================================================================================================
    //  Ambiente de cada zona
    // =================================================================================================

    /** Sonidos propios de cada parte de la casa: goteo y cadenas en el sótano, viento en la torre, crujidos arriba. */
    static void ambienteZonas(ServerLevel l, int t) {
        if (t % 40 != 0) return;
        var r = l.getRandom();
        for (ServerPlayer j : l.players()) {
            if (r.nextFloat() > 0.45F) continue;
            double x = j.getX(), y = j.getY(), z = j.getZ();
            boolean casa = x > -9 && x < 9 && z > -1 && z < 13;
            boolean torre = x >= 8 && x <= 13 && z >= -3 && z <= 3;
            if (casa && y < 64.5) {
                Sonidos.para(j, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.AMBIENT, 0.9F, 0.7F + r.nextFloat() * 0.4F);
                if (r.nextFloat() < 0.4F) Sonidos.para(j, Sonidos.CADENAS, SoundSource.AMBIENT, 0.35F, 0.6F);
                l.sendParticles(ParticleTypes.DRIPPING_WATER, x + r.nextGaussian() * 2, 64.9, z + r.nextGaussian() * 2, 1, 0, 0, 0, 0);
            } else if (torre && y >= 69) {
                Sonidos.para(j, SoundEvents.ELYTRA_FLYING, SoundSource.AMBIENT, 0.18F + (float) (y - 69) * 0.015F, 0.35F);
            } else if (casa && y >= 75) {
                Sonidos.para(j, SoundEvents.CREAKING_AMBIENT, SoundSource.AMBIENT, 0.35F, 0.5F + r.nextFloat() * 0.2F);
            } else if (casa && y >= 70 && r.nextFloat() < 0.4F) {
                Sonidos.para(j, Sonidos.PASO, SoundSource.AMBIENT, 0.3F, 0.6F);
            }
        }
    }

    // =================================================================================================
    //  La persecución
    // =================================================================================================

    private static final int DURACION = 20 * 20;
    private static Modelo perseguidor;
    /** Cuerpo invisible que camina de verdad por la casa (escaleras, puertas, pasillos); el modelo va montado en él. */
    private static net.minecraft.world.entity.monster.zombie.Husk cuerpo;
    private static int desde, t;
    private static Vec3 pos, ultimaPos;
    private static final List<BlockPos> PUERTAS = new ArrayList<>();
    private static final Set<UUID> SALVADOS = new HashSet<>();
    private static final Set<UUID> ATRAPADOS = new HashSet<>();

    static boolean persiguiendo() {
        return perseguidor != null;
    }

    /** El Krampus entra por la puerta: hay 20 s para llegar al árbol del salón. */
    static void empezarPersecucion(ServerLevel l, int tick) {
        quitarPersecucion();
        SALVADOS.clear();
        ATRAPADOS.clear();
        t = desde = tick;
        pos = ultimaPos = new Vec3(0.5, 65, -3.5);
        cuerpo = new net.minecraft.world.entity.monster.zombie.Husk(net.minecraft.world.entity.EntityType.HUSK, l);
        cuerpo.snapTo(pos.x, pos.y, pos.z, 0F, 0F);
        cuerpo.setInvisible(true);
        cuerpo.setSilent(true);
        cuerpo.setInvulnerable(true);
        cuerpo.setPersistenceRequired();
        cuerpo.setCanPickUpLoot(false);
        cuerpo.goalSelector.removeAllGoals(g -> true);
        var dano = cuerpo.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
        if (dano != null) dano.setBaseValue(0);
        cuerpo.addTag(Jefe.ETIQUETA + "_persecucion");
        net.pastaland.eventos.funciones.Piezas.registrar(cuerpo);
        l.addFreshEntity(cuerpo);
        perseguidor = Modelo.crear(l, pos, 0F, 0.55F, cuerpo);
        abrirPuertas(l, true);
        perseguidor.ojosBrillantes(true, 0xFF2020);
        Sonidos.en(l, pos, Sonidos.PORTAZO, 3F, 0.7F);
        Sonidos.en(l, pos, Sonidos.RUGIDO, 3F, 1F);
        l.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1, pos.z, 40, 0.6, 1, 0.6, 0.03);
        for (ServerPlayer j : l.players()) {
            GestorEvento.titulo(j, Component.literal("¡CORRED AL ÁRBOL!").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD),
                    Component.literal("El Krampus oyó las campanas… tenéis 20 segundos").withStyle(ChatFormatting.GRAY));
            Sonidos.para(j, Sonidos.LATIDO, SoundSource.HOSTILE, 1.4F, 1.3F);
        }
    }

    /** Devuelve true cuando la persecución terminó (todos a salvo o atrapados, o se acabó el tiempo). */
    static boolean tickPersecucion(ServerLevel l, int tick, boolean dificil) {
        if (perseguidor == null) return true;
        t = tick;
        Vec3 arbol = Escenarios.ARBOL;
        ServerPlayer objetivo = null;
        double mejor = 1e9;
        boolean quedan = false;
        for (ServerPlayer j : l.players()) {
            if (j.isSpectator()) continue;
            UUID u = j.getUUID();
            if (SALVADOS.contains(u) || ATRAPADOS.contains(u)) continue;
            double dx = j.getX() - arbol.x, dz = j.getZ() - arbol.z;
            if (dx * dx + dz * dz < 3.2 * 3.2 && Math.abs(j.getY() - arbol.y) < 2.5) {
                SALVADOS.add(u);
                j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("🎄 ¡A salvo junto al árbol!").withStyle(ChatFormatting.GREEN)));
                Sonidos.para(j, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.MASTER, 1F, 1.4F);
                continue;
            }
            quedan = true;
            double d = j.position().distanceToSqr(pos);
            if (d < mejor) {
                mejor = d;
                objetivo = j;
            }
        }
        if (!quedan || t - desde >= DURACION) {
            terminarPersecucion(l);
            return true;
        }
        // Primero ruge en la puerta (1,5 s para reaccionar); después va a por el más cercano, atravesando paredes.
        if (t - desde < 30) {
            if (t % 2 == 0) perseguidor.aplicar(Animaciones.rugir(t, (t - desde) / 30F), 2);
            return false;
        }
        Vec3 meta = objetivo.position();
        pos = cuerpo.position();
        Vec3 d = meta.subtract(pos);
        double dist = Math.sqrt(d.x * d.x + d.z * d.z);
        var vel = cuerpo.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (vel != null) vel.setBaseValue(dificil ? 0.36 : 0.32);
        cuerpo.setTarget(null);
        // Sigue caminos de verdad: rodea muebles, sube escaleras y cruza puertas.
        if (t % 8 == 0 || cuerpo.getNavigation().isDone()) cuerpo.getNavigation().moveTo(objetivo, 1.0);
        // Si se traba 3 segundos, avanza como un fantasma entre humo.
        if ((t - desde) % 60 == 0) {
            if (pos.distanceToSqr(ultimaPos) < 0.8 * 0.8 && dist > 2) {
                Vec3 salto = pos.add(d.x / dist * Math.min(3, dist - 1), 0, d.z / dist * Math.min(3, dist - 1));
                l.sendParticles(ParticleTypes.SOUL, pos.x, pos.y + 1, pos.z, 20, 0.4, 0.8, 0.4, 0.02);
                cuerpo.teleportTo(salto.x, Math.abs(meta.y - pos.y) < 3 ? meta.y : pos.y, salto.z);
                cuerpo.getNavigation().stop();
                Sonidos.en(l, salto, Sonidos.SUSURRO, 2F, 0.6F);
                pos = cuerpo.position();
            }
            ultimaPos = pos;
        }
        if (t % 2 == 0) perseguidor.aplicar(Animaciones.caminar(t, 1.5F), 2);
        // Pasos que retumban y una sombra de humo detrás.
        if (t % 6 == 0) {
            Sonidos.en(l, pos, Sonidos.PASO, 2.4F, 0.75F);
            l.playSound(null, cuerpo.blockPosition(), SoundEvents.WOOD_STEP, SoundSource.HOSTILE, 1.5F, 0.6F);
        }
        if (t % 2 == 0) {
            l.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 0.1, pos.z, 3, 0.4, 0.05, 0.4, 0.005);
            l.sendParticles(ParticleTypes.SQUID_INK, pos.x, pos.y + 0.05, pos.z, 2, 0.5, 0, 0.5, 0);
        }
        int quedanSeg = (DURACION - (t - desde)) / 20;
        if ((t - desde) % 20 == 0 && quedanSeg <= 5 && quedanSeg > 0) {
            for (ServerPlayer j : l.players()) {
                j.displayClientMessage(Component.literal("⏳ " + quedanSeg).withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
            }
        }
        if (dist < 1.4 && Math.abs(objetivo.getY() - pos.y) < 2) atrapar(l, objetivo);
        return false;
    }

    private static void atrapar(ServerLevel l, ServerPlayer j) {
        ATRAPADOS.add(j.getUUID());
        Sonidos.para(j, Sonidos.RUGIDO, SoundSource.HOSTILE, 1.5F, 1.1F);
        j.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 50, 0, false, false));
        j.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 80, 0, false, false));
        Vec3 v = Escenarios.LLEGADA_ESFERA;
        j.teleportTo(l, v.x, v.y, v.z, Set.of(), 0F, 0F, true);
        for (ServerPlayer o : l.players()) {
            o.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("😈 El Krampus atrapó a " + j.getGameProfile().name()
                    + " y lo lanzó a la nieve.").withStyle(ChatFormatting.DARK_RED)));
        }
    }

    private static void terminarPersecucion(ServerLevel l) {
        if (perseguidor == null) return;
        l.sendParticles(ParticleTypes.LARGE_SMOKE, pos.x, pos.y + 1, pos.z, 50, 0.6, 1, 0.6, 0.04);
        Sonidos.en(l, pos, Sonidos.RISA, 2F, 0.8F);
        quitarPersecucion();
    }

    /** Abre todas las puertas de la casa para la persecución (y las vuelve a cerrar al terminar). */
    private static void abrirPuertas(ServerLevel l, boolean abrir) {
        if (abrir) {
            PUERTAS.clear();
            for (BlockPos p : BlockPos.betweenClosed(-20, 60, -20, 20, 90, 20)) {
                var s = l.getBlockState(p);
                if (s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock && s.getValue(net.minecraft.world.level.block.DoorBlock.HALF)
                        == net.minecraft.world.level.block.state.properties.DoubleBlockHalf.LOWER && !s.getValue(net.minecraft.world.level.block.DoorBlock.OPEN)) {
                    PUERTAS.add(p.immutable());
                }
            }
        }
        for (BlockPos p : PUERTAS) {
            var s = l.getBlockState(p);
            if (s.getBlock() instanceof net.minecraft.world.level.block.DoorBlock d) d.setOpen(null, l, s, p, abrir);
        }
        if (!abrir) PUERTAS.clear();
    }

    static int salvados() {
        return SALVADOS.size();
    }

    static int atrapados() {
        return ATRAPADOS.size();
    }

    static void quitarPersecucion() {
        if (perseguidor != null) perseguidor.quitar();
        perseguidor = null;
        if (cuerpo != null) {
            ServerLevel l = (ServerLevel) cuerpo.level();
            net.pastaland.eventos.funciones.Piezas.quitar(cuerpo);
            abrirPuertas(l, false);
        }
        cuerpo = null;
    }

    static void quitar() {
        quitarPersecucion();
        ojos.clear();
    }

    // =================================================================================================
    //  El diario de Tomi y Lucía
    // =================================================================================================

    static final String[] DIARIO = {
            "📖 Diario de Lucía, 24 de diciembre: «Tomi dice que anoche algo rascaba la puerta. Yo no oí nada… pero el muñeco de nieve ahora mira hacia la casa.»",
            "📖 Diario de Tomi: «Papá dijo que no bajáramos al sótano. Esta noche se oyen cadenas ahí abajo, y huele a carbón.»",
            "📖 Diario de Lucía: «Escondimos las campanas de su trineo por toda la casa. Sin sus campanas no puede irse… ni llevarse a nadie.»",
            "📖 Diario de Tomi: «Ya sabe dónde están. Si alguien lee esto: colgad las campanas y haced sonar la cajita de música. "
                    + "Abre la puerta de su guarida.»"};

    /** La última página, clavada en el altar de la guarida. */
    static final String ULTIMA_PAGINA = "ÚLTIMA PÁGINA DEL DIARIO\n\nSi la melodía abre su guarida,\nque alguien más valiente que nosotros\n"
            + "entre y lo venza.\nAsí los regalos volverán a casa\ny la nieve volverá a ser blanca.\n\n— Tomi y Lucía";

    static Component pagina(int n) {
        return Component.literal(DIARIO[Mth.clamp(n, 0, DIARIO.length - 1)]).withStyle(ChatFormatting.YELLOW, ChatFormatting.ITALIC);
    }
}
