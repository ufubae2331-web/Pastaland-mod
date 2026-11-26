package net.pastaland.eventos.funciones;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * Coro de aldeanos: por la noche, los aldeanos que están cerca de la campana de su aldea se juntan a cantar
 * villancicos (con sonidos de bloque musical y notas sobre sus cabezas) cada pocos minutos, si hay algún
 * jugador cerca para escucharlos. No necesita el paquete de recursos.
 */
public final class Coro {

    /** Una canción: notas de bloque musical (0 = Fa#3 … 24 = Fa#5; -1 = silencio), duraciones en pulsos y bajo. */
    private record Cancion(String nombre, int pulso, int[] notas, int[] duraciones, int[] bajos) {
    }

    private static final Cancion JINGLE = new Cancion("Jingle Bells", 5,
            new int[]{10, 10, 10, 10, 10, 10, 10, 13, 6, 8, 10, 11, 11, 11, 11, 11, 10, 10, 10, 10, 8, 8, 10, 8, 13,
                    10, 10, 10, 10, 10, 10, 10, 13, 6, 8, 10, 11, 11, 11, 11, 11, 10, 10, 10, 13, 13, 11, 8, 6},
            new int[]{1, 1, 2, 1, 1, 2, 1, 1, 1, 1, 4, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 2, 2,
                    1, 1, 2, 1, 1, 2, 1, 1, 1, 1, 4, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 4},
            new int[]{6, 6, 6, 6, 11, 6, 1, 1, 6, 6, 6, 6, 11, 6, 1, 6});
    private static final Cancion NOCHE_DE_PAZ = new Cancion("Noche de Paz", 7,
            new int[]{13, 15, 13, 10, 13, 15, 13, 10, 20, 20, 17, 18, 18, 13, 15, 15, 18, 17, 15, 13, 15, 13, 10,
                    15, 15, 18, 17, 15, 13, 15, 13, 10, 20, 20, 23, 20, 17, 18, 22, 18, 13, 10, 13, 11, 8, 6},
            new int[]{3, 1, 2, 6, 3, 1, 2, 6, 4, 2, 6, 4, 2, 6, 4, 2, 3, 1, 2, 3, 1, 2, 6,
                    4, 2, 3, 1, 2, 3, 1, 2, 6, 4, 2, 3, 1, 2, 6, 6, 3, 1, 2, 3, 1, 2, 12},
            new int[]{1, 1, 1, 1, 8, 8, 6, 6, 3, 3, 6, 6, 3, 3, 6, 6, 8, 8, 6, 6, 6, 8, 6, 6});
    private static final Cancion WE_WISH = new Cancion("We Wish You a Merry Christmas", 6,
            new int[]{1, 6, 6, 8, 6, 5, 3, 3, 3, 8, 8, 10, 8, 6, 5, 1, 1, 10, 10, 11, 10, 8, 6, 3, 1, 1, 3, 8, 5, 6},
            new int[]{1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 3},
            new int[]{6, 11, 8, 1, 6, 11, 1, 6});
    private static final Cancion[] CANCIONES = {JINGLE, NOCHE_DE_PAZ, WE_WISH};

    /** Instrumento de cada voz del coro. */
    private static final List<Holder<SoundEvent>> VOCES = List.of(SoundEvents.NOTE_BLOCK_FLUTE, SoundEvents.NOTE_BLOCK_BELL,
            SoundEvents.NOTE_BLOCK_CHIME, SoundEvents.NOTE_BLOCK_HARP, SoundEvents.NOTE_BLOCK_XYLOPHONE);

    private static final class Actuacion {
        final ServerLevel level;
        final BlockPos campana;
        final List<Villager> coro;
        final Cancion cancion;
        int tick = 0;
        int nota = 0;
        int siguiente = 0;
        int bajo = 0;

        Actuacion(ServerLevel level, BlockPos campana, List<Villager> coro, Cancion cancion) {
            this.level = level;
            this.campana = campana;
            this.coro = coro;
            this.cancion = cancion;
        }
    }

    /** Campanas conocidas y el tick en que pueden volver a cantar. */
    private static final Map<BlockPos, Integer> CAMPANAS = new HashMap<>();
    private static final List<Actuacion> ACTUANDO = new ArrayList<>();
    private static int cancionSiguiente = 0;

    private Coro() {
    }

    private static float tono(int nota) {
        return (float) Math.pow(2.0, (nota - 12) / 12.0);
    }

    public static void alTick(MinecraftServer server, int tick) {
        for (Iterator<Actuacion> it = ACTUANDO.iterator(); it.hasNext(); ) {
            if (!avanzar(it.next())) it.remove();
        }
        if (tick % 600 != 0 || !GestorEvento.activo() || !PastaLandEventos.config().coroAldeanos) return;
        ServerLevel level = server.overworld();
        long hora = level.getDayTime() % 24000;
        if (hora < 12500 || hora > 23000) return;
        buscarCampanas(level, tick);
        PastaLandEventos.LOGGER.debug("Coro: {} campanas conocidas", CAMPANAS.size());
        for (Map.Entry<BlockPos, Integer> e : CAMPANAS.entrySet()) {
            BlockPos c = e.getKey();
            if (tick < e.getValue() || ACTUANDO.stream().anyMatch(a -> a.campana.equals(c))) continue;
            if (!level.isLoaded(c) || !level.getBlockState(c).is(Blocks.BELL)) continue;
            boolean publico = level.players().stream().anyMatch(j -> j.blockPosition().distSqr(c) < 40 * 40);
            if (!publico) continue;
            List<Villager> coro = level.getEntitiesOfClass(Villager.class, new AABB(c).inflate(12), v -> v.isAlive() && !v.isSleeping());
            if (coro.size() < 2) continue;
            e.setValue(tick + 20 * 60 * 3 + level.getRandom().nextInt(20 * 60 * 2));
            empezar(level, c, coro.subList(0, Math.min(6, coro.size())));
        }
    }

    private static void buscarCampanas(ServerLevel level, int tick) {
        CAMPANAS.keySet().removeIf(c -> level.isLoaded(c) && !level.getBlockState(c).is(Blocks.BELL));
        for (ServerPlayer j : level.players()) {
            if (!level.isVillage(j.blockPosition())) continue;
            BlockPos p = j.blockPosition();
            for (BlockPos b : BlockPos.betweenClosed(p.offset(-32, -10, -32), p.offset(32, 10, 32))) {
                if (level.getBlockState(b).is(Blocks.BELL) && !CAMPANAS.containsKey(b)) {
                    CAMPANAS.put(b.immutable(), tick + level.getRandom().nextInt(20 * 60));
                }
            }
        }
    }

    /** Para el OP: el coro canta ya en la campana más cercana (hasta 32 bloques). Devuelve un error o null. */
    public static String forzar(ServerPlayer j) {
        ServerLevel level = (ServerLevel) j.level();
        BlockPos mejor = null;
        for (BlockPos b : BlockPos.betweenClosed(j.blockPosition().offset(-32, -10, -32), j.blockPosition().offset(32, 10, 32))) {
            if (level.getBlockState(b).is(Blocks.BELL) && (mejor == null || b.distSqr(j.blockPosition()) < mejor.distSqr(j.blockPosition()))) {
                mejor = b.immutable();
            }
        }
        if (mejor == null) return "No hay ninguna campana a menos de 32 bloques.";
        List<Villager> coro = level.getEntitiesOfClass(Villager.class, new AABB(mejor).inflate(12), v -> v.isAlive() && !v.isSleeping());
        if (coro.size() < 2) return "Hacen falta al menos 2 aldeanos despiertos a menos de 12 bloques de la campana.";
        empezar(level, mejor, coro.subList(0, Math.min(6, coro.size())));
        return null;
    }

    private static void empezar(ServerLevel level, BlockPos campana, List<Villager> coro) {
        PastaLandEventos.LOGGER.info("Coro de aldeanos en {} ({} aldeanos)", campana.toShortString(), coro.size());
        Cancion c = CANCIONES[cancionSiguiente++ % CANCIONES.length];
        ACTUANDO.add(new Actuacion(level, campana, new ArrayList<>(coro), c));
        level.playSound(null, campana, SoundEvents.BELL_BLOCK, SoundSource.RECORDS, 1.2F, 1F);
        for (ServerPlayer j : level.players()) {
            if (j.blockPosition().distSqr(campana) < 40 * 40) {
                j.connection.send(new net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket(
                        net.minecraft.network.chat.Component.literal("🎶 Los aldeanos cantan «" + c.nombre() + "»")
                                .withStyle(net.minecraft.ChatFormatting.AQUA)));
            }
        }
    }

    /** Avanza la actuación un tick. Devuelve false cuando termina. */
    private static boolean avanzar(Actuacion a) {
        a.coro.removeIf(v -> !v.isAlive() || v.isRemoved());
        if (a.coro.isEmpty()) return false;
        Vec3 cv = Vec3.atCenterOf(a.campana);
        for (Villager v : a.coro) v.getLookControl().setLookAt(cv.x, cv.y, cv.z);
        Cancion c = a.cancion;
        // Bajo: una nota cada 4 pulsos, sonando en la campana.
        if (a.tick % (c.pulso() * 4) == 0) {
            int b = c.bajos()[a.bajo++ % c.bajos().length];
            a.level.playSound(null, a.campana, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.RECORDS, 0.9F, tono(b));
        }
        if (a.tick >= a.siguiente) {
            if (a.nota >= c.notas().length) return false;
            int n = c.notas()[a.nota];
            if (n >= 0) {
                // La melodía la canta todo el coro a la vez, cada aldeano con su instrumento.
                for (int i = 0; i < a.coro.size(); i++) {
                    Villager v = a.coro.get(i);
                    Holder<SoundEvent> voz = VOCES.get(i % VOCES.size());
                    a.level.playSound(null, v.blockPosition(), voz.value(), SoundSource.RECORDS, 0.55F, tono(n));
                    // Partícula de nota: el color depende del tono (como en un bloque musical).
                    a.level.sendParticles(ParticleTypes.NOTE, v.getX(), v.getY() + v.getBbHeight() + 0.5, v.getZ(), 0, n / 24.0, 0, 0, 1);
                }
            }
            a.siguiente = a.tick + c.duraciones()[a.nota] * c.pulso();
            a.nota++;
        }
        a.tick++;
        return true;
    }
}
