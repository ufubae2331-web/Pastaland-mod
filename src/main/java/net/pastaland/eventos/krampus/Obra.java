package net.pastaland.eventos.krampus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CrossCollisionBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.BedPart;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Lista de bloques a colocar, que se van poniendo poco a poco (unos miles por tick) para no congelar el
 * servidor. Se colocan sin avisar a los vecinos: así no se caen la nieve, las velas ni las antorchas.
 */
public final class Obra {

    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private final Map<BlockPos, BlockState> bloques = new LinkedHashMap<>();
    private List<Map.Entry<BlockPos, BlockState>> cola;
    private int hecho = 0;
    public final RandomSource r;

    public Obra(long semilla) {
        this.r = RandomSource.create(semilla);
    }

    public Obra set(int x, int y, int z, BlockState b) {
        bloques.put(new BlockPos(x, y, z), b);
        return this;
    }

    public Obra set(int x, int y, int z, Block b) {
        return set(x, y, z, b.defaultBlockState());
    }

    public BlockState get(int x, int y, int z) {
        return bloques.get(new BlockPos(x, y, z));
    }

    /** True si en la obra no hay nada (o aire) en esa posición. */
    public boolean esAire(int x, int y, int z) {
        BlockState b = get(x, y, z);
        return b == null || b.isAir();
    }

    public Obra caja(int x1, int y1, int z1, int x2, int y2, int z2, BlockState b) {
        for (int x = Math.min(x1, x2); x <= Math.max(x1, x2); x++)
            for (int y = Math.min(y1, y2); y <= Math.max(y1, y2); y++)
                for (int z = Math.min(z1, z2); z <= Math.max(z1, z2); z++) set(x, y, z, b);
        return this;
    }

    public Obra caja(int x1, int y1, int z1, int x2, int y2, int z2, Block b) {
        return caja(x1, y1, z1, x2, y2, z2, b.defaultBlockState());
    }

    /** Paredes huecas (solo el borde en X y Z). */
    public Obra paredes(int x1, int y1, int z1, int x2, int y2, int z2, BlockState b) {
        for (int y = y1; y <= y2; y++) {
            for (int x = x1; x <= x2; x++) {
                set(x, y, z1, b);
                set(x, y, z2, b);
            }
            for (int z = z1; z <= z2; z++) {
                set(x1, y, z, b);
                set(x2, y, z, b);
            }
        }
        return this;
    }

    public Obra aire(int x1, int y1, int z1, int x2, int y2, int z2) {
        return caja(x1, y1, z1, x2, y2, z2, Blocks.AIR);
    }

    // ---- Ayudas para bloques con estado ----------------------------------------------------------

    public static BlockState mira(Block b, Direction d) {
        return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
    }

    public static BlockState escalon(Block b, Direction d, boolean arriba) {
        return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d)
                .setValue(BlockStateProperties.HALF, arriba ? Half.TOP : Half.BOTTOM);
    }

    /** Tronco o pilar acostado sobre el eje {@code a}. */
    public static BlockState eje(Block b, Direction.Axis a) {
        return b.defaultBlockState().setValue(BlockStateProperties.AXIS, a);
    }

    /** Trampilla: abierta queda pegada al lado contrario de {@code d}; cerrada, arriba o abajo del bloque. */
    public static BlockState trampilla(Block b, Direction d, boolean abierta, boolean arriba) {
        return b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d)
                .setValue(BlockStateProperties.OPEN, abierta).setValue(BlockStateProperties.HALF, arriba ? Half.TOP : Half.BOTTOM);
    }

    public static BlockState losaArriba(Block b) {
        return b.defaultBlockState().setValue(BlockStateProperties.SLAB_TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP);
    }

    public static BlockState encendido(Block b) {
        return b.defaultBlockState().setValue(BlockStateProperties.LIT, true);
    }

    public static BlockState velas(Block b, int n) {
        return b.defaultBlockState().setValue(BlockStateProperties.CANDLES, n).setValue(BlockStateProperties.LIT, true);
    }

    public static BlockState hojas(Block b) {
        return b.defaultBlockState().setValue(BlockStateProperties.PERSISTENT, true);
    }

    public static BlockState luz(int nivel) {
        return Blocks.LIGHT.defaultBlockState().setValue(BlockStateProperties.LEVEL, nivel);
    }

    public static BlockState colgando(Block b) {
        return b.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
    }

    public static BlockState nieve(int capas) {
        return Blocks.SNOW.defaultBlockState().setValue(BlockStateProperties.LAYERS, capas);
    }

    public Obra puerta(int x, int y, int z, Block b, Direction d) {
        BlockState s = b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
        set(x, y, z, s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.LOWER));
        set(x, y + 1, z, s.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, DoubleBlockHalf.UPPER));
        return this;
    }

    /** Cama con la cabecera hacia {@code d}. */
    public Obra cama(int x, int y, int z, Block b, Direction d) {
        BlockState s = b.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, d);
        set(x, y, z, s.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
        set(x + d.getStepX(), y, z + d.getStepZ(), s.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
        return this;
    }

    // ---- Colocar -------------------------------------------------------------------------------

    public int total() {
        return bloques.size();
    }

    /** Coloca hasta {@code cuantos} bloques. Devuelve true cuando ya terminó. */
    public boolean avanzar(ServerLevel level, int cuantos) {
        if (cola == null) {
            conectar();
            cola = new ArrayList<>(bloques.entrySet());
            // Primero los bloques sólidos y después lo que se apoya en ellos (nieve, velas, faroles...).
            cola.sort((a, b) -> Boolean.compare(apoyado(a.getValue()), apoyado(b.getValue())));
        }
        int fin = Math.min(cola.size(), hecho + cuantos);
        // Además del máximo de bloques, un presupuesto de ~8 ms por tick para no tirar los TPS.
        long limite = System.nanoTime() + 8_000_000L;
        for (; hecho < fin; hecho++) {
            Map.Entry<BlockPos, BlockState> e = cola.get(hecho);
            level.setBlock(e.getKey(), e.getValue(), FLAGS);
            if ((hecho & 255) == 255 && System.nanoTime() > limite) {
                hecho++;
                break;
            }
        }
        return hecho >= cola.size();
    }

    /**
     * Como se coloca sin avisar a los vecinos, vallas, paneles y barrotes no se unirían solos (quedarían como postes):
     * se calculan aquí sus uniones con lo que tienen al lado en la obra.
     */
    private void conectar() {
        for (Map.Entry<BlockPos, BlockState> e : bloques.entrySet()) {
            BlockState s = e.getValue();
            if (!(s.getBlock() instanceof CrossCollisionBlock)) continue;
            boolean valla = s.getBlock() instanceof FenceBlock;
            for (Map.Entry<Direction, net.minecraft.world.level.block.state.properties.BooleanProperty> d
                    : CrossCollisionBlock.PROPERTY_BY_DIRECTION.entrySet()) {
                BlockState v = bloques.get(e.getKey().relative(d.getKey()));
                boolean une = v != null && !v.isAir() && (v.getBlock() instanceof CrossCollisionBlock
                        ? (v.getBlock() instanceof FenceBlock) == valla
                        : v.isSolidRender() || v.getBlock() instanceof FenceGateBlock);
                s = s.setValue(d.getValue(), une);
            }
            e.setValue(s);
        }
    }

    private static boolean apoyado(BlockState s) {
        return !s.isAir() && !s.canOcclude();
    }

    public float progreso() {
        return cola == null || cola.isEmpty() ? 0F : (float) hecho / cola.size();
    }
}
