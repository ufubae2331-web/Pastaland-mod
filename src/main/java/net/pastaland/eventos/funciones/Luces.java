package net.pastaland.eventos.funciones;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.evento.GestorEvento;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Luces de Navidad: bombillas de colores sobre las vallas de las aldeas, que parpadean de noche.
 * Son decoración temporal (no tocan ningún bloque) y desaparecen al terminar el evento.
 */
public final class Luces {

    private static final BlockState[] COLORES = {Blocks.RED_STAINED_GLASS.defaultBlockState(), Blocks.LIME_STAINED_GLASS.defaultBlockState(),
            Blocks.YELLOW_STAINED_GLASS.defaultBlockState(), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(),
            Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), Blocks.MAGENTA_STAINED_GLASS.defaultBlockState()};
    private static final int RADIO = 24;
    private static final int MAXIMO = 300;
    private static final Brightness ENCENDIDA = new Brightness(15, 15);

    private record Clave(ServerLevel level, BlockPos pos) {
    }

    private static final Map<Clave, Display.BlockDisplay> LUCES = new HashMap<>();

    private Luces() {
    }

    public static void alTick(MinecraftServer server, int tick) {
        boolean activas = GestorEvento.activo() && PastaLandEventos.config().lucesNavidad;
        if (!activas) {
            if (!LUCES.isEmpty()) quitarTodas();
            return;
        }
        if (tick % 100 == 0) buscar(server);
        if (tick % 20 == 0) parpadear(server, tick / 20);
    }

    private static void buscar(MinecraftServer server) {
        Set<Clave> queridas = new HashSet<>();
        for (ServerLevel level : server.getAllLevels()) {
            for (ServerPlayer j : level.players()) {
                BlockPos centro = j.blockPosition();
                if (!level.isVillage(centro)) continue;
                BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
                for (int x = -RADIO; x <= RADIO && queridas.size() < MAXIMO; x++) {
                    for (int z = -RADIO; z <= RADIO && queridas.size() < MAXIMO; z++) {
                        for (int y = -6; y <= 8; y++) {
                            m.set(centro.getX() + x, centro.getY() + y, centro.getZ() + z);
                            BlockState b = level.getBlockState(m);
                            if (b.is(BlockTags.FENCES) && !level.getBlockState(m.above()).is(BlockTags.FENCES)
                                    && level.getBlockState(m.above()).isAir() && level.isVillage(m)) {
                                queridas.add(new Clave(level, m.immutable()));
                            }
                        }
                    }
                }
            }
        }
        for (Iterator<Map.Entry<Clave, Display.BlockDisplay>> it = LUCES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Clave, Display.BlockDisplay> e = it.next();
            if (!queridas.contains(e.getKey()) || !e.getKey().level().getBlockState(e.getKey().pos()).is(BlockTags.FENCES)) {
                Piezas.quitar(e.getValue());
                it.remove();
            }
        }
        for (Clave c : queridas) {
            if (LUCES.containsKey(c)) continue;
            BlockPos p = c.pos();
            BlockState color = COLORES[Math.floorMod(p.getX() * 7 + p.getZ() * 13 + p.getY(), COLORES.length)];
            Display.BlockDisplay luz = Piezas.bloque(c.level(), Vec3.atBottomCenterOf(p).add(0, 1.0, 0), color,
                    new Vector3f(0F, 0.08F, 0F), 0.18F, false);
            Piezas.anadir(c.level(), luz);
            LUCES.put(c, luz);
        }
    }

    /** De noche, la mitad de las bombillas se encienden y la otra mitad se apagan, alternando. */
    private static void parpadear(MinecraftServer server, int segundo) {
        for (Map.Entry<Clave, Display.BlockDisplay> e : LUCES.entrySet()) {
            ServerLevel level = e.getKey().level();
            long hora = level.getDayTime() % 24000;
            boolean noche = hora >= 12500 && hora < 23500;
            BlockPos p = e.getKey().pos();
            boolean grupo = ((p.getX() + p.getZ()) & 1) == 0;
            boolean encendida = !noche || (grupo == ((segundo & 1) == 0)) || level.getRandom().nextInt(6) == 0;
            e.getValue().setBrightnessOverride(encendida && noche ? ENCENDIDA : null);
        }
    }

    public static void quitarTodas() {
        LUCES.values().forEach(Piezas::quitar);
        LUCES.clear();
    }

    public static int cantidad() {
        return LUCES.size();
    }
}
