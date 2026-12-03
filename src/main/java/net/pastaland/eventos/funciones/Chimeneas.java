package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chimeneas navideñas: las fogatas encendidas que hay cerca de los jugadores echan chispas rojas y verdes con
 * el humo. En Nochebuena, a la hora configurada, Papá Noel baja por algunas de ellas y deja un regalo al lado.
 */
public final class Chimeneas {

    private static final DustParticleOptions ROJO = new DustParticleOptions(0xFF2A2A, 0.9F);
    private static final DustParticleOptions VERDE = new DustParticleOptions(0x2AE05A, 0.9F);
    /** Fogatas vistas hace poco: posición -> tick en que se vieron. */
    private static final Map<BlockPos, Integer> VISTAS = new HashMap<>();
    /** Visitas de Papá Noel pendientes: posición de la fogata y ticks que faltan. */
    private static final List<Object[]> VISITAS = new ArrayList<>();
    private static final int MAX_VISITAS = 6;

    private Chimeneas() {
    }

    private static boolean activas() {
        return GestorEvento.activo() && PastaLandEventos.config().chimeneas;
    }

    public static void alTick(MinecraftServer server, int tick) {
        if (!activas()) {
            VISTAS.clear();
            VISITAS.clear();
            return;
        }
        ServerLevel level = server.overworld();
        if (tick % 40 == 0) buscar(level, tick);
        if (tick % 8 == 0) chispas(level);
        if (tick % 200 == 0) quizaNochebuena(server, tick);
        tickVisitas(level);
    }

    /** Recorre los chunks cargados alrededor de los jugadores buscando fogatas encendidas. */
    private static void buscar(ServerLevel level, int tick) {
        Set<Long> vistos = new HashSet<>();
        for (ServerPlayer j : level.players()) {
            ChunkPos c = j.chunkPosition();
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    if (!vistos.add(ChunkPos.asLong(c.x + dx, c.z + dz))) continue;
                    LevelChunk chunk = level.getChunkSource().getChunkNow(c.x + dx, c.z + dz);
                    if (chunk == null) continue;
                    for (BlockEntity be : chunk.getBlockEntities().values()) {
                        if (!(be instanceof CampfireBlockEntity)) continue;
                        BlockState b = be.getBlockState();
                        if (b.hasProperty(CampfireBlock.LIT) && b.getValue(CampfireBlock.LIT)) VISTAS.put(be.getBlockPos().immutable(), tick);
                    }
                }
            }
        }
        // Olvida las que no se ven desde hace 10 minutos.
        VISTAS.values().removeIf(t -> tick - t > 20 * 600);
    }

    private static void chispas(ServerLevel level) {
        for (BlockPos p : VISTAS.keySet()) {
            if (!level.isLoaded(p)) continue;
            BlockState b = level.getBlockState(p);
            if (!(b.getBlock() instanceof CampfireBlock) || !b.getValue(CampfireBlock.LIT)) continue;
            DustParticleOptions c = level.getRandom().nextBoolean() ? ROJO : VERDE;
            level.sendParticles(c, p.getX() + 0.5, p.getY() + 1.4 + level.getRandom().nextDouble() * 2.5, p.getZ() + 0.5, 1, 0.25, 0.3, 0.25, 0);
        }
    }

    // ---- Nochebuena ----------------------------------------------------------------------------

    private static void quizaNochebuena(MinecraftServer server, int tick) {
        var ahora = PastaLandEventos.config().ahora();
        if (ahora.getMonthValue() != 12 || ahora.getDayOfMonth() != 24 || ahora.getHour() < PastaLandEventos.config().chimeneasHora) return;
        if (DatosEvento.get().chimeneasAno == ahora.getYear()) return;
        if (VISTAS.isEmpty()) return; // Se intenta otra vez cuando alguien tenga una fogata encendida cerca.
        bajarPorChimeneas(server);
    }

    /** Programa las visitas de Papá Noel (también lo usa el OP). Devuelve cuántas chimeneas visitará. */
    public static int bajarPorChimeneas(MinecraftServer server) {
        DatosEvento.get().chimeneasAno = PastaLandEventos.config().ahora().getYear();
        DatosEvento.marcar();
        List<BlockPos> todas = new ArrayList<>(VISTAS.keySet());
        Collections.shuffle(todas);
        List<BlockPos> elegidas = new ArrayList<>();
        for (BlockPos p : todas) {
            // Una por casa: lejos de las ya elegidas.
            if (elegidas.stream().anyMatch(e -> e.distSqr(p) < 16 * 16)) continue;
            elegidas.add(p);
            if (elegidas.size() >= MAX_VISITAS) break;
        }
        for (int i = 0; i < elegidas.size(); i++) VISITAS.add(new Object[]{elegidas.get(i), 60 + i * 20 * 15});
        if (!elegidas.isEmpty()) {
            server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(Component.literal(
                    "🎅 Es Nochebuena… Papá Noel va a bajar por algunas chimeneas. ¡Atentos a las fogatas!").withStyle(ChatFormatting.GOLD)), false);
        }
        return elegidas.size();
    }

    private static void tickVisitas(ServerLevel level) {
        for (Iterator<Object[]> it = VISITAS.iterator(); it.hasNext(); ) {
            Object[] v = it.next();
            BlockPos p = (BlockPos) v[0];
            int quedan = (Integer) v[1] - 1;
            v[1] = quedan;
            if (quedan == 40) {
                // Aviso: hollín y cascabeles cayendo por la chimenea.
                level.sendParticles(ParticleTypes.LARGE_SMOKE, p.getX() + 0.5, p.getY() + 3, p.getZ() + 0.5, 30, 0.3, 1.5, 0.3, 0.02);
                level.playSound(null, p, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.NEUTRAL, 1.5F, 1.2F);
            }
            if (quedan > 0) continue;
            it.remove();
            if (!level.isLoaded(p)) continue;
            Vec3 sitio = alLado(level, p);
            level.sendParticles(ParticleTypes.CLOUD, p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5, 25, 0.4, 0.4, 0.4, 0.05);
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.getX() + 0.5, p.getY() + 1.2, p.getZ() + 0.5, 30, 0.4, 0.4, 0.4, 0.3);
            level.playSound(null, p, SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.NEUTRAL, 1.5F, 1.0F);
            level.playSound(null, p, SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1F, 0.6F);
            Regalos.crear(level, sitio, sitio.y + 4, 20 * 60 * 30, "chimenea");
            ServerPlayer cerca = Lugares.jugadorCerca(level, p.getX(), p.getZ(), 64);
            if (cerca != null) {
                level.getServer().getPlayerList().broadcastSystemMessage(GestorEvento.prefijo().append(Component.literal(
                        "🎅 ¡Papá Noel bajó por una chimenea cerca de " + cerca.getGameProfile().name() + " y dejó un regalo!")
                        .withStyle(ChatFormatting.GOLD)), false);
            }
        }
    }

    /** Un hueco libre con suelo firme junto a la fogata (o encima, si no hay otro). */
    private static Vec3 alLado(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos q = p.relative(d);
            if (level.getBlockState(q).isAir() && level.getBlockState(q.below()).isSolidRender()) {
                return new Vec3(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
            }
        }
        return new Vec3(p.getX() + 0.5, p.getY() + 1, p.getZ() + 0.5);
    }

    public static int vistas() {
        return VISTAS.size();
    }
}
