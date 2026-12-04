package net.pastaland.eventos.krampus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * Los dos escenarios de la Pesadilla del Krampus, construidos bloque a bloque:
 * <ul>
 *   <li><b>La esfera de nieve</b>: una bola de cristal enorme con un barrio nevado de noche y una casa de dos pisos
 *   con desván, abandonada a medias tras la visita del Krampus.</li>
 *   <li><b>La guarida</b>: una arena circular de piedra negra, rodeada de rocas, árboles muertos, jaulas y cadenas,
 *   bajo una niebla roja. Ahí cae el Krampus.</li>
 * </ul>
 * La casa: puerta al norte (z = 0), chimenea en la pared oeste, árbol de Navidad seco en el salón.
 */
public final class Escenarios {

    /** Se sube al cambiar algo de los escenarios: obliga a reconstruirlos. */
    public static final int VERSION = 7; // 7: casa nueva (entramado, porche, buhardillas, muebles) y uniones de vallas y vidrios

    // ---- Esfera de nieve --------------------------------------------------------------------------
    public static final int SUELO = 64;
    public static final int RADIO_ESFERA = 32;
    public static final int CENTRO_ESFERA_Y = 58;
    public static final Vec3 LLEGADA_ESFERA = new Vec3(0.5, 65, -22.5);
    /** Portal de la chimenea (centro de la boca de la chimenea). */
    public static final Vec3 CHIMENEA = new Vec3(-7.5, 66.5, 6.5);
    /** Árbol de Navidad seco del salón (donde se cuelgan las campanas). */
    public static final Vec3 ARBOL = new Vec3(-3.5, 66, 10.5);
    /** Cajita de música sobre la repisa de la chimenea. */
    public static final Vec3 CAJITA = new Vec3(-6.6, 68.2, 6.5);
    /** Las cuatro campanas escondidas: cocina, cuarto de los niños, desván y cobertizo. */
    public static final Vec3[] CAMPANAS = {
            new Vec3(6.5, 67.1, 9.5),
            new Vec3(-6.4, 71.15, 2.3),
            new Vec3(5.5, 78.05, 6.5),
            new Vec3(14.5, 66.1, 9.5)};
    public static final String[] DONDE = {"la cocina", "el cuarto de los niños", "el desván", "el cobertizo del patio"};
    /** Sitios donde se asoma el Krampus para asustar (y hacia dónde mira). */
    public static final Vec3[] SUSTOS = {
            new Vec3(-5.5, 65, -3.5),   // en el jardín, delante de la ventana del salón
            new Vec3(0.5, 71, 11.5),    // al fondo del pasillo de arriba
            new Vec3(5.5, 66, 6.5),     // en la cocina
            new Vec3(-12.5, 65, 6.5),   // fuera, junto a la chimenea
            new Vec3(0.5, 76, 9.5)};    // en el desván
    /** Muñeco de nieve (su cabeza gira para mirar a los jugadores). */
    public static final BlockPos CABEZA_MUNECO = new BlockPos(-7, 67, -9);
    /** Lámparas que parpadean. */
    public static final List<BlockPos> LAMPARAS = new ArrayList<>();

    // ---- Guarida ----------------------------------------------------------------------------------
    public static final int RADIO_ARENA = 25;
    public static final Vec3 LLEGADA_GUARIDA = new Vec3(0.5, 65, 19.5);
    public static final Vec3 CENTRO_GUARIDA = new Vec3(0.5, 65, -1.5);

    private Escenarios() {
    }

    private static BlockState b(Block b) {
        return b.defaultBlockState();
    }

    // =================================================================================================
    //  ESFERA DE NIEVE
    // =================================================================================================

    public static Obra esfera() {
        Obra o = new Obra(2512);
        LAMPARAS.clear();
        int R = RADIO_ESFERA;
        // Limpieza de todo el volumen (por si se reconstruye).
        o.aire(-R, SUELO - 3, -R, R, CENTRO_ESFERA_Y + R, R);
        // Cúpula de cristal y base de madera oscura con borde dorado.
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                for (int y = SUELO - 3; y <= CENTRO_ESFERA_Y + R; y++) {
                    double d = Math.sqrt(x * x + (y - CENTRO_ESFERA_Y) * (y - CENTRO_ESFERA_Y) + z * z);
                    if (d > R) continue;
                    if (d > R - 1.2) {
                        if (y <= SUELO + 1) o.set(x, y, z, y == SUELO + 1 ? Blocks.GOLD_BLOCK : Blocks.DARK_OAK_PLANKS);
                        else o.set(x, y, z, b(Blocks.GLASS));
                    } else if (y < SUELO) {
                        o.set(x, y, z, Blocks.DIRT);
                    } else if (y == SUELO) {
                        o.set(x, y, z, Blocks.SNOW_BLOCK);
                    }
                }
            }
        }
        // Nieve en el suelo, a montones.
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                if (x * x + z * z > 29 * 29) continue;
                int capas = 1 + o.r.nextInt(3);
                if (o.r.nextFloat() < 0.15F) capas += 2;
                o.set(x, SUELO + 1, z, Obra.nieve(capas));
            }
        }
        jardin(o);
        casa(o);
        cobertizo(o);
        return o;
    }

    private static void jardin(Obra o) {
        // Camino hasta la puerta (pisado, sin nieve) con huellas de pezuña de la nieve hasta la casa.
        for (int z = -24; z <= -3; z++) {
            for (int x = -1; x <= 1; x++) {
                o.set(x, SUELO, z, o.r.nextFloat() < 0.3F ? Blocks.GRAVEL : Blocks.COARSE_DIRT);
                o.set(x, SUELO + 1, z, o.r.nextFloat() < 0.35F ? Obra.nieve(1) : b(Blocks.AIR));
            }
        }
        for (int i = 0; i < 14; i++) {
            int x = -18 + i + (i % 2) * 2, z = -16 + i;
            o.set(x, SUELO, z, Blocks.SOUL_SOIL);
            o.set(x, SUELO + 1, z, Blocks.AIR);
        }
        // Farolas (la tercera, rota).
        for (int z : new int[]{-20, -14, -8}) {
            for (int x : new int[]{-3, 3}) {
                o.caja(x, SUELO + 1, z, x, SUELO + 3, z, Blocks.DARK_OAK_FENCE);
                if (!(z == -8 && x == 3)) o.set(x, SUELO + 4, z, Blocks.LANTERN);
                else o.set(x, SUELO + 4, z, Blocks.IRON_CHAIN);
            }
        }
        // Valla blanca alrededor del jardín, con hueco en el camino.
        for (int x = -15; x <= 15; x++) {
            if (Math.abs(x) > 1) o.set(x, SUELO + 1, -5, Blocks.PALE_OAK_FENCE);
            o.set(x, SUELO + 1, 18, Blocks.PALE_OAK_FENCE);
        }
        for (int z = -5; z <= 18; z++) {
            o.set(-15, SUELO + 1, z, Blocks.PALE_OAK_FENCE);
            o.set(15, SUELO + 1, z, Blocks.PALE_OAK_FENCE);
        }
        o.set(-15, SUELO + 1, 3, Blocks.AIR);
        o.set(15, SUELO + 1, 12, Blocks.AIR);
        // Muñeco de nieve con cabeza de calabaza tallada (gira la cabeza siguiendo a los jugadores).
        // (Lana blanca en medio: con dos bloques de nieve y la calabaza se formaría un gólem de nieve de verdad.)
        o.set(-7, SUELO + 1, -9, Blocks.SNOW_BLOCK).set(-7, SUELO + 2, -9, Blocks.WHITE_WOOL);
        o.set(CABEZA_MUNECO.getX(), CABEZA_MUNECO.getY(), CABEZA_MUNECO.getZ(), Obra.mira(Blocks.CARVED_PUMPKIN, Direction.NORTH));
        o.set(-8, SUELO + 2, -9, Blocks.DEAD_BUSH).set(-6, SUELO + 2, -9, Blocks.DEAD_BUSH);
        o.set(-7, SUELO + 4, -9, Blocks.BLACK_CARPET);
        // Abetos nevados y árboles muertos por todo el borde.
        int[][] arboles = {{-20, -10}, {-24, 2}, {-19, 14}, {-10, 23}, {6, 24}, {19, 16}, {24, 2}, {20, -12}, {11, -21},
                {-11, -22}, {-25, -4}, {9, -14}, {-12, -14}, {22, 9}, {-22, 8}, {0, 26}};
        for (int i = 0; i < arboles.length; i++) {
            if (i % 3 == 2) arbolMuerto(o, arboles[i][0], arboles[i][1]);
            else abeto(o, arboles[i][0], arboles[i][1], 7 + o.r.nextInt(5));
        }
        // (El trineo volcado y los regalos reventados del jardín son modelos 3D: ver AdornosCasa.)
        o.set(-10, SUELO + 1, -2, Blocks.REDSTONE_WIRE).set(9, SUELO + 1, -9, Blocks.REDSTONE_WIRE);
    }

    private static void abeto(Obra o, int x, int z, int h) {
        o.caja(x, SUELO + 1, z, x, SUELO + h, z, Blocks.SPRUCE_LOG);
        for (int y = SUELO + 3; y <= SUELO + h; y++) {
            int rad = Math.max(0, (SUELO + h - y) / 2 + ((y % 2 == 0) ? 1 : 0));
            rad = Math.min(rad, 3);
            for (int dx = -rad; dx <= rad; dx++)
                for (int dz = -rad; dz <= rad; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) > rad + 1 || (dx == 0 && dz == 0)) continue;
                    o.set(x + dx, y, z + dz, Obra.hojas(Blocks.SPRUCE_LEAVES));
                    if (o.get(x + dx, y + 1, z + dz) == null) o.set(x + dx, y + 1, z + dz, Obra.nieve(1));
                }
        }
        o.set(x, SUELO + h + 1, z, Obra.hojas(Blocks.SPRUCE_LEAVES));
        o.set(x, SUELO + h + 2, z, Obra.nieve(2));
    }

    private static void arbolMuerto(Obra o, int x, int z) {
        int h = 6 + o.r.nextInt(4);
        o.caja(x, SUELO + 1, z, x, SUELO + h, z, Blocks.DARK_OAK_LOG);
        Direction[] dirs = {Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST};
        for (int i = 0; i < 4; i++) {
            Direction d = dirs[o.r.nextInt(4)];
            int y = SUELO + 3 + o.r.nextInt(h - 2);
            for (int k = 1; k <= 2 + o.r.nextInt(2); k++) o.set(x + d.getStepX() * k, y + k / 2, z + d.getStepZ() * k, Blocks.DARK_OAK_FENCE);
        }
    }

    // ---- Casa ---------------------------------------------------------------------------------------
    // Planta: x = -8..8, z = 0..12. Suelos en y = 65 (planta baja), 70 (primer piso) y 75 (desván).
    // Las posiciones del juego (campanas, árbol, chimenea, cajita, sustos, carteles) dependen de esta planta.

    /** Pared exterior: planta baja de piedra envejecida, primer piso de estuco blanco. */
    private static BlockState pared(Obra o, int y) {
        if (y == SUELO + 1) return b(Blocks.POLISHED_DEEPSLATE);
        if (y <= 69) {
            float f = o.r.nextFloat();
            return b(f < 0.14F ? Blocks.CRACKED_STONE_BRICKS : f < 0.26F ? Blocks.MOSSY_STONE_BRICKS : Blocks.STONE_BRICKS);
        }
        return b(Blocks.CALCITE);
    }

    /** Vidrio que se une a los lados (se coloca sin actualizar vecinos). */
    private static BlockState vidrio(Direction.Axis a) {
        BlockState s = b(Blocks.GLASS_PANE);
        return a == Direction.Axis.X
                ? s.setValue(BlockStateProperties.EAST, true).setValue(BlockStateProperties.WEST, true)
                : s.setValue(BlockStateProperties.NORTH, true).setValue(BlockStateProperties.SOUTH, true);
    }

    /**
     * Ventana de dos de alto y {@code ancho} de ancho en una pared exterior, con dintel de madera, alféizar y postigos
     * abiertos por fuera. {@code fuera}: hacia dónde da la ventana; se extiende hacia la derecha de quien mira afuera.
     */
    private static void ventana(Obra o, int x, int y, int z, int ancho, Direction fuera, boolean postigos) {
        Direction lado = fuera.getClockWise();
        int fx = fuera.getStepX(), fz = fuera.getStepZ();
        for (int i = 0; i < ancho; i++) {
            int px = x + lado.getStepX() * i, pz = z + lado.getStepZ() * i;
            o.caja(px, y, pz, px, y + 1, pz, vidrio(lado.getAxis()));
            o.set(px, y + 2, pz, Obra.eje(Blocks.STRIPPED_DARK_OAK_LOG, lado.getAxis()));
            o.set(px + fx, y - 1, pz + fz, Obra.trampilla(Blocks.SPRUCE_TRAPDOOR, fuera.getOpposite(), false, true));
        }
        if (!postigos) return;
        for (int k : new int[]{-1, ancho}) {
            int px = x + lado.getStepX() * k + fx, pz = z + lado.getStepZ() * k + fz;
            o.caja(px, y, pz, px, y + 1, pz, Obra.trampilla(Blocks.DARK_OAK_TRAPDOOR, fuera, true, false));
        }
    }

    private static void casa(Obra o) {
        BlockState barril = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
        BlockState suelo = b(Blocks.DARK_OAK_PLANKS);
        BlockState tabique = b(Blocks.SPRUCE_PLANKS);
        BlockState viga = Obra.eje(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X);
        BlockState vigaZ = Obra.eje(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z);

        // ---- Cimientos, suelos y muros ----
        o.caja(-9, SUELO, -1, 9, SUELO, 13, Blocks.COBBLED_DEEPSLATE);
        o.caja(-7, SUELO + 1, 1, 7, SUELO + 1, 11, suelo);
        o.aire(-7, SUELO + 2, 1, 7, 74, 11);
        for (int y = SUELO + 1; y <= 74; y++) {
            for (int x = -8; x <= 8; x++) {
                o.set(x, y, 0, pared(o, y));
                o.set(x, y, 12, pared(o, y));
            }
            for (int z = 1; z <= 11; z++) {
                o.set(-8, y, z, pared(o, y));
                o.set(8, y, z, pared(o, y));
            }
        }
        // Entramado: vigas a la altura de cada piso, postes en las esquinas y montantes.
        for (int y : new int[]{70, 74}) {
            o.caja(-8, y, 0, 8, y, 0, viga).caja(-8, y, 12, 8, y, 12, viga);
            o.caja(-8, y, 0, -8, y, 12, vigaZ).caja(8, y, 0, 8, y, 12, vigaZ);
        }
        for (int[] c : new int[][]{{-8, 0}, {8, 0}, {-8, 12}, {8, 12}}) o.caja(c[0], SUELO + 1, c[1], c[0], 74, c[1], Blocks.DARK_OAK_LOG);
        for (int x : new int[]{-3, 3}) {
            o.caja(x, 71, 0, x, 73, 0, Blocks.DARK_OAK_LOG).caja(x, 71, 12, x, 73, 12, Blocks.DARK_OAK_LOG);
        }
        o.caja(8, 71, 6, 8, 73, 6, Blocks.DARK_OAK_LOG);
        // Zócalo de piedra alrededor y ménsulas bajo la viga del primer piso.
        for (int x = -9; x <= 9; x++) {
            o.set(x, SUELO + 1, 13, Obra.escalon(Blocks.STONE_BRICK_STAIRS, Direction.NORTH, false));
            if (Math.abs(x) > 4) o.set(x, SUELO + 1, -1, Obra.escalon(Blocks.STONE_BRICK_STAIRS, Direction.SOUTH, false));
        }
        for (int z = 0; z <= 12; z++) {
            o.set(9, SUELO + 1, z, Obra.escalon(Blocks.STONE_BRICK_STAIRS, Direction.WEST, false));
            if (z < 4 || z > 8) o.set(-9, SUELO + 1, z, Obra.escalon(Blocks.STONE_BRICK_STAIRS, Direction.EAST, false));
        }
        for (int x : new int[]{-6, -3, 0, 3, 6}) o.set(x, 69, 13, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.NORTH, true));
        for (int z : new int[]{1, 6, 11}) o.set(9, 69, z, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.WEST, true));
        for (int z : new int[]{1, 11}) o.set(-9, 69, z, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.EAST, true));

        // ---- Ventanas ----
        for (int y : new int[]{67, 72}) {
            // (cada ventana se extiende hacia la derecha de quien mira afuera)
            ventana(o, -6, y, 0, 2, Direction.NORTH, true);     // x -6, -5
            ventana(o, 5, y, 0, 2, Direction.NORTH, true);      // x 5, 6
            ventana(o, -5, y, 12, 2, Direction.SOUTH, true);    // x -5, -6
            ventana(o, 6, y, 12, 2, Direction.SOUTH, true);     // x 6, 5
            ventana(o, 8, y, 2, 2, Direction.EAST, true);       // z 2, 3
            ventana(o, -8, y, 10, 2, Direction.WEST, true);     // z 10, 9
        }
        ventana(o, 8, 72, 9, 2, Direction.EAST, true);          // z 9, 10 (abajo están los armarios de la cocina)
        ventana(o, -8, 67, 3, 2, Direction.WEST, false);        // z 3, 2 (al lado de la chimenea)
        ventana(o, -8, 72, 3, 2, Direction.WEST, false);
        ventana(o, -1, 72, 0, 3, Direction.NORTH, false);       // ventanal del pasillo de arriba: x -1, 0, 1
        ventana(o, 1, 72, 12, 2, Direction.SOUTH, false);       // al fondo del rellano: x 1, 0
        // Algunos vidrios rotos.
        o.set(-5, 68, 0, Blocks.AIR).set(6, 73, 12, Blocks.AIR).set(-8, 72, 9, Blocks.AIR).set(8, 73, 10, Blocks.AIR);

        // ---- Porche ----
        o.caja(-4, SUELO + 1, -4, 4, SUELO + 1, -1, Blocks.SPRUCE_PLANKS);
        o.aire(-4, SUELO + 2, -4, 4, 69, -1);
        for (int x = -1; x <= 1; x++) o.set(x, SUELO + 1, -5, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
        for (int x : new int[]{-4, -2, 2, 4}) o.caja(x, SUELO + 2, -4, x, 69, -4, Blocks.STRIPPED_DARK_OAK_LOG);
        for (int x : new int[]{-3, 3}) o.set(x, SUELO + 2, -4, Blocks.DARK_OAK_FENCE);
        for (int z = -3; z <= -1; z++) {
            o.set(-4, SUELO + 2, z, Blocks.DARK_OAK_FENCE);
            o.set(4, SUELO + 2, z, Blocks.DARK_OAK_FENCE);
        }
        for (int x : new int[]{-3, -1, 0, 1, 3}) o.set(x, 69, -4, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, true));
        o.caja(-5, 70, -4, 5, 70, -4, viga);
        o.caja(-4, 70, -3, 4, 70, -1, Obra.losaArriba(Blocks.SPRUCE_SLAB));
        for (int x = -5; x <= 5; x++) {
            o.set(x, 70, -5, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, false));
            for (int z = -4; z <= -1; z++) o.set(x, 71, z, Blocks.DEEPSLATE_TILE_SLAB);
        }
        o.set(-3, 69, -2, Obra.colgando(Blocks.LANTERN)).set(3, 69, -2, Obra.colgando(Blocks.LANTERN));
        // Mecedora y felpudo.
        o.set(-3, SUELO + 2, -2, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
        o.set(-3, SUELO + 2, -1, Obra.trampilla(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH, true, false));
        o.set(-3, SUELO + 2, -3, Obra.trampilla(Blocks.SPRUCE_TRAPDOOR, Direction.SOUTH, true, false));
        o.set(0, SUELO + 2, -1, Blocks.BROWN_CARPET);
        // Puerta con su marco y una mancha (la corona es 3D: ver AdornosCasa).
        o.puerta(0, 66, 0, Blocks.DARK_OAK_DOOR, Direction.SOUTH);
        o.set(-1, 66, 0, Blocks.STRIPPED_DARK_OAK_LOG).set(-1, 67, 0, Blocks.STRIPPED_DARK_OAK_LOG)
                .set(1, 66, 0, Blocks.STRIPPED_DARK_OAK_LOG).set(1, 67, 0, Blocks.STRIPPED_DARK_OAK_LOG);
        o.caja(-1, 68, 0, 1, 68, 0, viga);
        o.set(-1, 66, -2, Blocks.REDSTONE_WIRE).set(0, 66, -3, Blocks.REDSTONE_WIRE);

        // ---- Tejado a dos aguas (cumbrera a lo largo de X) con alero, aguilones y nieve ----
        for (int i = 0; i <= 7; i++) {
            int y = 75 + i;
            int zn = -1 + i, zs = 13 - i;
            for (int x = -10; x <= 10; x++) {
                if (zn < zs) {
                    o.set(x, y, zn, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, false));
                    o.set(x, y, zs, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
                } else {
                    o.set(x, y, zn, Blocks.DEEPSLATE_TILE_SLAB);
                    o.set(x, y + 1, zn, Obra.nieve(2));
                }
            }
            // Aguilón de madera en los bordes del alero.
            o.set(-10, y - 1, zn, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, true));
            o.set(10, y - 1, zn, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, true));
            if (zn < zs) {
                o.set(-10, y - 1, zs, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.NORTH, true));
                o.set(10, y - 1, zs, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.NORTH, true));
            }
            // Hastiales de estuco con entramado.
            for (int z = zn + 1; z < zs; z++) {
                BlockState h = (z == 6) ? b(Blocks.DARK_OAK_LOG) : b(Blocks.CALCITE);
                o.set(-8, y, z, h);
                o.set(8, y, z, h);
            }
            if (y > 75) o.aire(-7, y, zn + 1, 7, y, zs - 1);
        }
        for (int x = -9; x <= 9; x++) {
            o.set(x, 74, -1, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, true));
            o.set(x, 74, 13, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.NORTH, true));
        }
        // Ventanas redondas del desván en los hastiales.
        for (int x : new int[]{-8, 8}) {
            o.set(x, 77, 5, vidrio(Direction.Axis.Z)).set(x, 77, 7, vidrio(Direction.Axis.Z));
            o.caja(x, 76, 6, x, 78, 6, vidrio(Direction.Axis.Z));
        }
        // Buhardillas en el faldón delantero.
        for (int cx : new int[]{-5, 5}) buhardilla(o, cx);
        // Hastial sobre la entrada: un tejadito a dos aguas que cruza el faldón delantero.
        for (int z = -2; z <= 1; z++) {
            for (int k = 0; k <= 2; k++) {
                o.set(-3 + k, 75 + k, z, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.EAST, false));
                o.set(3 - k, 75 + k, z, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.WEST, false));
            }
            o.set(0, 78, z, Blocks.DEEPSLATE_TILE_SLAB).set(0, 79, z, Obra.nieve(1));
        }
        o.caja(-2, 75, -1, 2, 75, -1, Blocks.CALCITE).caja(-1, 76, -1, 1, 76, -1, Blocks.CALCITE).set(0, 77, -1, Blocks.DARK_OAK_LOG);
        o.set(0, 76, -1, vidrio(Direction.Axis.X));
        o.aire(-1, 76, 0, 1, 76, 0).set(0, 77, 1, Blocks.AIR);
        for (int k = 0; k <= 2; k++) {
            o.set(-3 + k, 74 + k, -2, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.EAST, true));
            o.set(3 - k, 74 + k, -2, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.WEST, true));
        }

        // ---- Chimenea exterior (oeste): ancha abajo, cuerpo estrecho y remate de piedra ----
        o.caja(-11, SUELO + 1, 4, -9, 75, 8, Blocks.BRICKS);
        o.caja(-11, 76, 5, -9, 86, 7, Blocks.BRICKS);
        for (int z = 4; z <= 8; z += 4) o.caja(-11, 76, z, -9, 76, z, Obra.escalon(Blocks.BRICK_STAIRS, z == 4 ? Direction.SOUTH : Direction.NORTH, false));
        o.caja(-12, 86, 4, -8, 86, 8, Blocks.STONE_BRICKS);
        o.caja(-11, 86, 5, -9, 86, 7, Blocks.BRICKS);
        for (int x = -12; x <= -8; x++) for (int z = 4; z <= 8; z++) {
            if (x == -12 || x == -8 || z == 4 || z == 8) o.set(x, 87, z, Blocks.STONE_BRICK_SLAB);
        }
        o.caja(-11, 87, 5, -9, 87, 7, Blocks.AIR);
        o.set(-10, 87, 6, Blocks.CAMPFIRE);
        // Hogar por dentro (el portal de la chimenea se abre aquí).
        o.caja(-8, 66, 4, -8, 69, 8, Blocks.BRICKS);
        o.aire(-10, 66, 5, -8, 67, 7);
        o.caja(-10, 65, 5, -9, 65, 7, Blocks.NETHERRACK);
        // Fogata y no fuego suelto: el fuego se propaga a la madera y quemaba la casa.
        o.set(-9, 66, 6, Obra.encendido(Blocks.CAMPFIRE));

        // ---- Planta baja ----
        o.caja(-7, 70, 1, 7, 70, 11, Blocks.SPRUCE_PLANKS);                     // techo / suelo de arriba
        for (int x : new int[]{-6, -2, 3, 7}) o.caja(x, 70, 1, x, 70, 11, vigaZ); // vigas a la vista
        // Tabiques con zócalo: salón (oeste) | recibidor con escalera | cocina-comedor (este).
        for (int x : new int[]{-1, 2}) {
            o.caja(x, 66, 1, x, 69, 11, tabique).caja(x, 66, 1, x, 66, 11, Blocks.DARK_OAK_PLANKS);
            o.aire(x, 66, 3, x, 67, 3).set(x, 68, 3, Obra.eje(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z));
        }
        // Escalera al primer piso (sube hacia el sur, entre x = 0 y x = 1).
        for (int i = 0; i < 4; i++) {
            o.set(0, 66 + i, 6 + i, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
            o.set(1, 66 + i, 6 + i, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
            o.caja(0, 66, 6 + i + 1, 1, 66 + i, 6 + i + 1, suelo);
        }
        o.aire(0, 70, 5, 1, 70, 9);
        o.set(0, 70, 10, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
        o.set(1, 70, 10, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
        // Recibidor: alfombra, perchero y farol de almas.
        o.caja(0, 66, 1, 1, 66, 4, Blocks.RED_CARPET);
        o.set(1, 66, 1, Blocks.DARK_OAK_FENCE).set(1, 67, 1, Blocks.DARK_OAK_FENCE);
        o.set(0, 69, 2, Obra.colgando(Blocks.SOUL_LANTERN));

        // Salón: chimenea con repisa, sofá, sillones, librería, reloj de pie y el árbol.
        o.caja(-6, 65, 4, -3, 65, 8, Blocks.RED_WOOL);
        for (int x = -6; x <= -3; x++) for (int z = 4; z <= 8; z++) {
            if (x == -6 || x == -3 || z == 4 || z == 8) o.set(x, 65, z, Blocks.BROWN_WOOL);
        }
        o.caja(-7, 66, 4, -7, 67, 4, Blocks.BRICKS).caja(-7, 66, 8, -7, 67, 8, Blocks.BRICKS);
        o.caja(-7, 68, 4, -7, 68, 8, Blocks.DARK_OAK_SLAB);
        o.set(-7, 69, 4, Obra.velas(Blocks.RED_CANDLE, 3)).set(-7, 69, 8, Obra.velas(Blocks.WHITE_CANDLE, 2));
        o.set(-6, 67, 4, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        o.set(-6, 67, 8, Blocks.GREEN_WALL_BANNER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        for (int z = 5; z <= 7; z++) o.set(-3, 66, z, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
        o.set(-3, 66, 4, Obra.trampilla(Blocks.SPRUCE_TRAPDOOR, Direction.NORTH, true, false));
        o.set(-3, 66, 8, Obra.trampilla(Blocks.SPRUCE_TRAPDOOR, Direction.SOUTH, true, false));
        o.set(-5, 66, 6, Obra.trampilla(Blocks.DARK_OAK_TRAPDOOR, Direction.NORTH, false, true));
        o.set(-5, 66, 2, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.NORTH, true));        // sillón volcado
        o.set(-3, 66, 2, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));       // sillón
        o.set(-2, 66, 2, Obra.trampilla(Blocks.SPRUCE_TRAPDOOR, Direction.EAST, true, false));
        o.caja(-2, 66, 4, -2, 68, 6, Blocks.BOOKSHELF);
        o.set(-2, 68, 5, Blocks.CHISELED_BOOKSHELF.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        // Reloj de pie en la esquina (la esfera es un objeto reloj colgado delante).
        o.set(-7, 66, 11, Blocks.DARK_OAK_PLANKS).set(-7, 67, 11, Blocks.STRIPPED_DARK_OAK_LOG).set(-7, 68, 11, Blocks.DARK_OAK_PLANKS)
                .set(-7, 69, 11, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.WEST, true));
        // Árbol de Navidad: tronco y tres pisos de ramas (los adornos 3D se cuelgan aparte).
        o.caja(-4, 66, 10, -4, 68, 10, Blocks.SPRUCE_LOG);
        for (int x = -6; x <= -2; x++) for (int z = 9; z <= 11; z++) {
            boolean esquina = (x == -6 || x == -2) && (z == 9 || z == 11);
            if (!esquina && !(x == -4 && z == 10)) o.set(x, 67, z, Obra.hojas(Blocks.SPRUCE_LEAVES));
        }
        for (int x = -5; x <= -3; x++) for (int z = 10; z <= 11; z++) if (!(x == -4 && z == 10)) o.set(x, 68, z, Obra.hojas(Blocks.SPRUCE_LEAVES));
        o.set(-4, 68, 9, Obra.hojas(Blocks.SPRUCE_LEAVES));
        o.set(-4, 69, 11, Obra.hojas(Blocks.SPRUCE_LEAVES));  // la estrella 3D va sobre el tronco
        o.set(-6, 66, 4, Blocks.REDSTONE_WIRE).set(-5, 66, 4, Blocks.REDSTONE_WIRE);

        // Comedor y cocina.
        for (int x = 3; x <= 7; x++) for (int z = 7; z <= 11; z++) o.set(x, 65, z, (x + z) % 2 == 0 ? b(Blocks.POLISHED_DEEPSLATE) : b(Blocks.CALCITE));
        o.caja(4, 66, 4, 5, 66, 6, Obra.losaArriba(Blocks.DARK_OAK_SLAB));
        o.set(4, 67, 5, Blocks.CAKE.defaultBlockState().setValue(BlockStateProperties.BITES, 5));
        o.set(5, 67, 4, Obra.velas(Blocks.BLACK_CANDLE, 2)).set(5, 67, 6, Obra.velas(Blocks.RED_CANDLE, 1));
        o.set(4, 67, 6, Blocks.FLOWER_POT).set(4, 67, 4, Blocks.POTTED_DEAD_BUSH);
        o.set(3, 66, 4, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
        o.set(3, 66, 6, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
        o.set(6, 66, 4, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
        o.set(6, 66, 6, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.NORTH, true));        // silla volcada
        o.set(4, 69, 5, Blocks.IRON_CHAIN).set(4, 68, 5, Obra.colgando(Blocks.SOUL_LANTERN));
        o.caja(3, 66, 1, 7, 66, 1, Blocks.DARK_OAK_PLANKS).set(7, 66, 2, Blocks.DARK_OAK_PLANKS);
        o.set(4, 67, 1, Blocks.DECORATED_POT).set(6, 67, 1, Obra.velas(Blocks.WHITE_CANDLE, 3)).set(7, 67, 2, Blocks.POTTED_FERN);
        // Cocina contra la pared este: fogones, despensa y armarios altos.
        for (int z = 7; z <= 11; z++) {
            o.set(7, 66, z, z % 2 == 0 ? Obra.mira(Blocks.SMOKER, Direction.WEST) : barril);
            o.set(7, 68, z, Obra.trampilla(Blocks.SPRUCE_TRAPDOOR, Direction.WEST, true, false));
        }
        o.set(7, 66, 9, Obra.encendido(Blocks.FURNACE).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        o.set(7, 67, 7, Blocks.DECORATED_POT).set(7, 67, 11, Blocks.POTTED_DEAD_BUSH);
        o.set(6, 66, 11, Blocks.WATER_CAULDRON).set(5, 66, 11, barril).set(4, 66, 11, barril);
        o.set(6, 66, 9, Obra.losaArriba(Blocks.POLISHED_DEEPSLATE_SLAB));
        o.set(5, 69, 9, Blocks.IRON_CHAIN).set(5, 69, 10, Blocks.IRON_CHAIN);
        o.set(5, 66, 8, Blocks.REDSTONE_WIRE).set(4, 66, 8, Blocks.REDSTONE_WIRE).set(4, 66, 9, Blocks.REDSTONE_WIRE);

        // Telarañas y lámparas que parpadean.
        for (int[] t : new int[][]{{-7, 69, 3}, {7, 69, 3}, {-6, 69, 11}, {3, 69, 11}, {-2, 69, 1}, {7, 74, 11}, {-7, 74, 1},
                {-3, 74, 11}, {3, 74, 1}, {-6, 79, 6}, {6, 78, 4}, {0, 80, 7}, {-2, 76, 9}}) {
            o.set(t[0], t[1], t[2], Blocks.COBWEB);
        }
        for (int[] l : new int[][]{{-4, 70, 6}, {5, 70, 6}, {-4, 75, 6}, {5, 75, 6}, {0, 75, 3}}) {
            o.set(l[0], l[1], l[2], Obra.encendido(Blocks.WAXED_OXIDIZED_COPPER_BULB));
            LAMPARAS.add(new BlockPos(l[0], l[1], l[2]));
        }

        // ---- Primer piso ----
        o.caja(-7, 75, 1, 7, 75, 11, Blocks.SPRUCE_PLANKS);                     // techo / suelo del desván
        for (int x = -1; x <= 2; x += 3) {
            o.caja(x, 71, 1, x, 74, 11, tabique).caja(x, 71, 1, x, 71, 11, Blocks.DARK_OAK_PLANKS);
            // Puertas a los cuartos desde el pasillo (z = 4) y desde el rellano de la escalera (z = 10).
            o.aire(x, 71, 4, x, 72, 4).aire(x, 71, 10, x, 72, 10);
            o.set(x, 73, 4, Obra.eje(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z)).set(x, 73, 10, Obra.eje(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.Z));
        }
        o.caja(0, 71, 10, 1, 74, 10, Blocks.AIR);
        o.aire(-2, 71, 10, -2, 72, 10).aire(3, 71, 10, 3, 72, 10);
        // Barandilla alrededor del hueco de la escalera.
        o.set(0, 71, 5, Blocks.DARK_OAK_FENCE).set(1, 71, 5, Blocks.DARK_OAK_FENCE);
        for (int z = 1; z <= 4; z++) o.set(1, 71, z, Blocks.RED_CARPET);
        // Cuarto de los niños (oeste): dos camas con mesilla, baúl de juguetes, librería y la calabaza.
        o.cama(-7, 71, 2, Blocks.RED_BED, Direction.SOUTH);
        o.cama(-7, 71, 8, Blocks.BLUE_BED, Direction.NORTH);
        o.set(-6, 71, 2, Blocks.AIR);
        o.set(-7, 71, 5, barril).set(-7, 72, 5, Obra.velas(Blocks.WHITE_CANDLE, 1));
        o.set(-2, 71, 6, Obra.mira(Blocks.CHEST, Direction.WEST));
        o.caja(-2, 71, 1, -2, 72, 2, Blocks.BOOKSHELF);
        o.set(-3, 71, 11, Obra.mira(Blocks.CARVED_PUMPKIN, Direction.NORTH));
        o.caja(-5, 71, 4, -4, 71, 6, Blocks.LIGHT_BLUE_CARPET);
        o.set(-4, 71, 7, Blocks.REDSTONE_WIRE).set(-3, 71, 7, Blocks.REDSTONE_WIRE).set(-3, 71, 8, Blocks.REDSTONE_WIRE);
        // Dormitorio (este): cama con mesillas, armario, tocador con espejo roto.
        o.cama(6, 71, 9, Blocks.WHITE_BED, Direction.SOUTH);
        o.set(7, 71, 10, barril).set(7, 72, 10, Obra.velas(Blocks.RED_CANDLE, 2));
        o.set(5, 71, 11, barril);
        o.caja(3, 71, 1, 4, 73, 1, Blocks.DARK_OAK_PLANKS);
        o.caja(3, 71, 2, 4, 72, 2, Obra.trampilla(Blocks.DARK_OAK_TRAPDOOR, Direction.SOUTH, true, false));
        o.set(7, 71, 6, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.EAST, true)).set(7, 72, 6, Blocks.TINTED_GLASS);
        o.set(6, 71, 6, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
        o.caja(4, 71, 6, 5, 71, 8, Blocks.RED_CARPET);
        o.set(3, 71, 11, Obra.mira(Blocks.CARVED_PUMPKIN, Direction.NORTH));
        o.set(5, 71, 5, Blocks.REDSTONE_WIRE).set(5, 71, 4, Blocks.REDSTONE_WIRE);
        // Escalera de mano al desván.
        for (int y = 71; y <= 75; y++) o.set(0, y, 1, Obra.mira(Blocks.LADDER, Direction.SOUTH));
        o.set(0, 70, 1, suelo);

        // ---- Desván ----
        for (int[] c : new int[][]{{-5, 81, 6}, {3, 81, 6}, {-2, 81, 6}}) o.caja(c[0], c[1] - 3, c[2], c[0], c[1], c[2], Blocks.IRON_CHAIN);
        o.set(-5, 77, 6, Blocks.IRON_BARS).set(-5, 76, 6, Blocks.SKELETON_SKULL);
        o.caja(-7, 81, 6, 7, 81, 6, Obra.eje(Blocks.DARK_OAK_LOG, Direction.Axis.X));   // viga de la cumbrera
        // Lo que se llevó el Krampus: barriles apilados (la campana está encima) y el saco 3D al lado.
        o.set(5, 76, 6, barril).set(5, 77, 6, barril);
        o.set(6, 76, 6, Blocks.HAY_BLOCK).set(6, 76, 7, Blocks.HAY_BLOCK).set(6, 77, 7, Blocks.HAY_BLOCK);
        o.set(-3, 76, 4, Blocks.BARREL).set(-3, 76, 8, Obra.mira(Blocks.CHEST, Direction.NORTH));
        o.set(2, 76, 8, Obra.velas(Blocks.RED_CANDLE, 4));
        o.set(-6, 76, 8, Blocks.BONE_BLOCK);
        o.set(1, 76, 3, Blocks.REDSTONE_WIRE).set(2, 76, 4, Blocks.REDSTONE_WIRE);
        o.set(-1, 76, 9, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));       // la mecedora del desván

        // Luz tenue para que se vea algo (bloques de luz invisibles).
        for (int[] l : new int[][]{{-4, 68, 3}, {5, 68, 9}, {0, 68, 4}, {-4, 73, 5}, {5, 73, 5}, {0, 73, 6}, {0, 77, 6}, {-4, 77, 6}, {4, 77, 6}}) {
            o.set(l[0], l[1], l[2], Obra.luz(l[1] < 70 ? 5 : 4));
        }
        // Resplandor de las guirnaldas y los faroles sobre la fachada, para que la casa se recorte en la noche.
        for (int x = -9; x <= 9; x += 3) {
            luzSiLibre(o, x, 73, -1, 7);
            luzSiLibre(o, x, 73, 13, 5);
        }
        for (int z = 0; z <= 12; z += 4) luzSiLibre(o, 9, 73, z, 5);
        for (int x = -3; x <= 3; x += 3) luzSiLibre(o, x, 68, -3, 8);
        luzSiLibre(o, 0, 77, -2, 5);
    }

    private static void luzSiLibre(Obra o, int x, int y, int z, int nivel) {
        if (o.esAire(x, y, z)) o.set(x, y, z, Obra.luz(nivel));
    }

    /** Buhardilla de tres de ancho centrada en {@code cx}, en el faldón delantero. */
    private static void buhardilla(Obra o, int cx) {
        // Frente en z = 1, costados hasta z = 2, tejadito a dos aguas por encima del faldón.
        o.aire(cx - 1, 76, 1, cx + 1, 78, 3).aire(cx - 1, 79, 2, cx + 1, 79, 3);
        o.caja(cx - 2, 76, 1, cx - 2, 78, 2, Blocks.CALCITE).caja(cx + 2, 76, 1, cx + 2, 78, 2, Blocks.CALCITE);
        o.caja(cx - 1, 76, 1, cx + 1, 79, 1, Blocks.CALCITE).set(cx, 80, 1, Blocks.CALCITE);
        o.caja(cx - 2, 76, 1, cx - 2, 78, 1, Blocks.DARK_OAK_LOG).caja(cx + 2, 76, 1, cx + 2, 78, 1, Blocks.DARK_OAK_LOG);
        o.caja(cx - 1, 77, 1, cx + 1, 77, 1, vidrio(Direction.Axis.X)).caja(cx - 1, 78, 1, cx + 1, 78, 1, Obra.eje(Blocks.STRIPPED_DARK_OAK_LOG, Direction.Axis.X));
        int[][] tejas = {{-3, 78}, {-2, 79}, {-1, 80}, {0, 80}, {1, 80}, {2, 79}, {3, 78}};
        for (int z = 0; z <= 4; z++) {
            for (int[] t : tejas) {
                if (t[1] < 76 + z) continue;          // queda por debajo del faldón: no se ve
                BlockState s = t[0] == 0 ? b(Blocks.DEEPSLATE_TILE_SLAB)
                        : Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, t[0] < 0 ? Direction.EAST : Direction.WEST, false);
                o.set(cx + t[0], t[1], z, s);
            }
            if (80 >= 76 + z) o.set(cx, 81, z, Obra.nieve(1));
        }
    }

    private static void cobertizo(Obra o) {
        o.caja(11, SUELO, 6, 18, SUELO, 13, Blocks.COBBLED_DEEPSLATE);
        o.caja(12, SUELO + 1, 7, 17, SUELO + 1, 12, Blocks.SPRUCE_PLANKS);
        o.paredes(12, SUELO + 2, 7, 17, SUELO + 4, 12, b(Blocks.SPRUCE_PLANKS));
        for (int[] c : new int[][]{{12, 7}, {17, 7}, {12, 12}, {17, 12}}) o.caja(c[0], SUELO + 1, c[1], c[0], SUELO + 4, c[1], Blocks.DARK_OAK_LOG);
        o.aire(13, SUELO + 2, 8, 16, SUELO + 5, 11);
        // Tejado a dos aguas (cumbrera a lo largo de X).
        for (int x = 11; x <= 18; x++) {
            o.set(x, SUELO + 5, 6, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, false));
            o.set(x, SUELO + 5, 13, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
            o.set(x, SUELO + 6, 7, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, false));
            o.set(x, SUELO + 6, 12, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
            o.set(x, SUELO + 7, 8, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, false));
            o.set(x, SUELO + 7, 11, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
            o.set(x, SUELO + 7, 9, Blocks.DEEPSLATE_TILE_SLAB).set(x, SUELO + 7, 10, Blocks.DEEPSLATE_TILE_SLAB);
            o.set(x, SUELO + 8, 9, Obra.nieve(2)).set(x, SUELO + 8, 10, Obra.nieve(2));
        }
        for (int x : new int[]{12, 17}) {
            o.caja(x, SUELO + 5, 8, x, SUELO + 6, 11, Blocks.SPRUCE_PLANKS);
            o.caja(x, SUELO + 5, 7, x, SUELO + 5, 7, Blocks.SPRUCE_PLANKS).caja(x, SUELO + 5, 12, x, SUELO + 5, 12, Blocks.SPRUCE_PLANKS);
        }
        o.puerta(12, SUELO + 2, 9, Blocks.SPRUCE_DOOR, Direction.EAST);
        o.set(12, SUELO + 2, 10, Blocks.SPRUCE_PLANKS);
        ventana(o, 17, SUELO + 2, 9, 2, Direction.EAST, true);
        // Banco de trabajo, herramientas y leña.
        o.set(16, SUELO + 2, 11, Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP)).set(16, SUELO + 2, 8, Blocks.ANVIL);
        o.set(13, SUELO + 2, 11, Blocks.CRAFTING_TABLE).set(14, SUELO + 2, 11, Blocks.SMITHING_TABLE);
        o.set(13, SUELO + 2, 8, Obra.eje(Blocks.SPRUCE_LOG, Direction.Axis.Z)).set(14, SUELO + 2, 8, Obra.eje(Blocks.SPRUCE_LOG, Direction.Axis.Z))
                .set(13, SUELO + 3, 8, Obra.eje(Blocks.SPRUCE_LOG, Direction.Axis.Z));
        o.set(14, SUELO + 5, 10, Blocks.IRON_CHAIN).set(14, SUELO + 4, 10, Obra.colgando(Blocks.LANTERN));
        o.set(15, SUELO + 2, 8, Blocks.REDSTONE_WIRE);
        // Leña apilada fuera, contra la pared.
        o.caja(18, SUELO + 1, 8, 18, SUELO + 2, 11, Obra.eje(Blocks.SPRUCE_LOG, Direction.Axis.Z));
    }

    // =================================================================================================
    //  GUARIDA DEL KRAMPUS
    // =================================================================================================

    public static Obra guarida() {
        Obra o = new Obra(666);
        int R = RADIO_ARENA;
        o.aire(-R - 8, SUELO - 4, -R - 8, R + 8, SUELO + 30, R + 8);
        Block[] suelo = {Blocks.BLACKSTONE, Blocks.POLISHED_BLACKSTONE_BRICKS, Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS,
                Blocks.BASALT, Blocks.SOUL_SOIL, Blocks.BLACKSTONE, Blocks.COAL_BLOCK};
        for (int x = -R - 7; x <= R + 7; x++) {
            for (int z = -R - 7; z <= R + 7; z++) {
                double d = Math.sqrt(x * x + z * z);
                if (d > R + 7) continue;
                o.caja(x, SUELO - 3, z, x, SUELO - 1, z, Blocks.BLACKSTONE);
                Block b = suelo[o.r.nextInt(suelo.length)];
                if (d < 4) b = Blocks.POLISHED_BLACKSTONE;
                if (Math.abs(d - 9) < 0.5 || Math.abs(d - 17) < 0.5) b = Blocks.CHISELED_POLISHED_BLACKSTONE;
                o.set(x, SUELO, z, b);
                if (d > R) {
                    // Rocas y columnas de basalto alrededor, cada vez más altas.
                    int h = (int) ((d - R) * 1.6) + o.r.nextInt(4);
                    if (o.r.nextFloat() < 0.12F) h += 6 + o.r.nextInt(10);
                    o.caja(x, SUELO + 1, z, x, SUELO + h, z, o.r.nextFloat() < 0.6F ? Blocks.BASALT : Blocks.BLACKSTONE);
                    // Vetas de magma en las rocas: brasas que se ven brillar alrededor de toda la arena.
                    for (int y = SUELO + 1; y <= SUELO + h; y++) if (o.r.nextFloat() < 0.07F) o.set(x, y, z, Blocks.MAGMA_BLOCK);
                }
                // Barrera invisible en el borde (para que nadie escape de la pelea).
                if (Math.abs(d - (R + 0.5)) < 0.75) o.caja(x, SUELO + 1, z, x, SUELO + 30, z, Blocks.BARRIER);
            }
        }
        // Grietas con magma y vetas de fuego de almas.
        for (int i = 0; i < 6; i++) {
            double a = i * Math.PI / 3 + 0.3;
            for (int k = 11; k < 22; k++) {
                int x = (int) Math.round(Math.cos(a) * k), z = (int) Math.round(Math.sin(a) * k);
                o.set(x, SUELO, z, k % 2 == 0 ? Blocks.MAGMA_BLOCK : Blocks.SOUL_SOIL);
                if (k % 5 == 0) o.set(x, SUELO + 1, z, Blocks.SOUL_FIRE);
            }
        }
        // Anillo de horcas con jaulas colgantes, árboles muertos, cráneos y velas.
        for (int i = 0; i < 10; i++) {
            double a = i * Math.PI * 2 / 10;
            int x = (int) Math.round(Math.cos(a) * (R - 2)), z = (int) Math.round(Math.sin(a) * (R - 2));
            if (i % 2 == 0) horca(o, x, z, a);
            else troncoRetorcido(o, x, z);
            int vx = (int) Math.round(Math.cos(a + 0.3) * (R - 4)), vz = (int) Math.round(Math.sin(a + 0.3) * (R - 4));
            o.set(vx, SUELO + 1, vz, Obra.velas(Blocks.RED_CANDLE, 1 + o.r.nextInt(4)));
            int cx = (int) Math.round(Math.cos(a - 0.25) * (R - 3)), cz = (int) Math.round(Math.sin(a - 0.25) * (R - 3));
            o.set(cx, SUELO + 1, cz, Blocks.BONE_BLOCK);
            o.set(cx, SUELO + 2, cz, Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, o.r.nextInt(16)));
        }
        // Hogueras alrededor del círculo interior: de almas (azul) y normales (brasas naranjas), alternadas.
        for (int i = 0; i < 12; i++) {
            double a = i * Math.PI / 6;
            o.set((int) Math.round(Math.cos(a) * 13), SUELO + 1, (int) Math.round(Math.sin(a) * 13),
                    Obra.encendido(i % 2 == 0 ? Blocks.SOUL_CAMPFIRE : Blocks.CAMPFIRE));
        }
        // Calderos de lava y braseros sobre las rocas, por fuera de la barrera: iluminan la arena de rojo
        // sin que nadie pueda caerse dentro.
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8 + 0.2;
            int x = (int) Math.round(Math.cos(a) * (R + 2)), z = (int) Math.round(Math.sin(a) * (R + 2));
            int y = SUELO + 1;
            while (y < SUELO + 20 && !o.esAire(x, y, z)) y++;
            o.set(x, y, z, i % 2 == 0 ? Blocks.LAVA_CAULDRON.defaultBlockState() : Obra.encendido(Blocks.CAMPFIRE));
            o.set(x, y - 1, z, Blocks.MAGMA_BLOCK);
        }
        // Grietas con lava de verdad, entre las rocas (detrás de la barrera), y piedra brillante escondida.
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4 + 0.55;
            for (int k = R + 2; k <= R + 6; k++) { // R+1 es la barrera
                int x = (int) Math.round(Math.cos(a) * k), z = (int) Math.round(Math.sin(a) * k);
                o.caja(x, SUELO + 1, z, x, SUELO + 12, z, Blocks.AIR);
                o.set(x, SUELO, z, Blocks.LAVA);
                o.set(x, SUELO - 1, z, Blocks.BLACKSTONE);
            }
        }
        // El trono del Krampus, al norte: piedra negra, cuernos de hueso y su saco.
        int tz = -R + 1;
        o.caja(-3, SUELO + 1, tz - 2, 3, SUELO + 1, tz + 1, Blocks.POLISHED_BLACKSTONE_BRICKS);
        o.caja(-2, SUELO + 2, tz - 1, 2, SUELO + 2, tz, Blocks.POLISHED_BLACKSTONE_BRICKS);
        o.caja(-2, SUELO + 3, tz - 1, 2, SUELO + 7, tz - 1, Blocks.POLISHED_BLACKSTONE_BRICKS);
        o.set(-2, SUELO + 3, tz, Blocks.POLISHED_BLACKSTONE_WALL).set(2, SUELO + 3, tz, Blocks.POLISHED_BLACKSTONE_WALL);
        o.set(0, SUELO + 3, tz, Obra.escalon(Blocks.POLISHED_BLACKSTONE_STAIRS, Direction.NORTH, false));
        for (int s : new int[]{-1, 1}) {
            for (int k = 0; k < 5; k++) o.set(s * (3 + k / 2), SUELO + 8 + k, tz - 1, Blocks.BONE_BLOCK);
        }
        o.set(0, SUELO + 8, tz - 1, Blocks.WITHER_SKELETON_SKULL);
        o.set(4, SUELO + 2, tz, Blocks.BROWN_WOOL).set(4, SUELO + 3, tz, Blocks.BROWN_WOOL).set(5, SUELO + 2, tz, Blocks.BROWN_WOOL);
        o.set(-4, SUELO + 2, tz, b(Blocks.SOUL_LANTERN));
        // Luz invisible por toda la arena: se juega viendo bien, la amenaza la ponen la niebla roja y el Krampus.
        for (int x = -R + 2; x <= R - 2; x += 4) {
            for (int z = -R + 2; z <= R - 2; z += 4) {
                if (x * x + z * z < (R - 2) * (R - 2)) o.set(x, SUELO + 3, z, Obra.luz(14));
            }
        }
        return o;
    }

    private static void horca(Obra o, int x, int z, double a) {
        o.caja(x, SUELO + 1, z, x, SUELO + 9, z, Blocks.DARK_OAK_LOG);
        int dx = (int) Math.round(-Math.cos(a) * 3), dz = (int) Math.round(-Math.sin(a) * 3);
        int pasos = Math.max(Math.abs(dx), Math.abs(dz));
        for (int k = 1; k <= pasos; k++) {
            o.set(x + dx * k / pasos, SUELO + 9, z + dz * k / pasos, Blocks.DARK_OAK_FENCE);
        }
        int jx = x + dx, jz = z + dz;
        o.caja(jx, SUELO + 6, jz, jx, SUELO + 8, jz, Blocks.IRON_CHAIN);
        o.caja(jx, SUELO + 3, jz, jx, SUELO + 5, jz, Blocks.IRON_BARS);
        o.set(jx, SUELO + 4, jz, Blocks.SOUL_LANTERN);
        o.set(jx, SUELO + 2, jz, Blocks.DARK_OAK_SLAB);
    }

    private static void troncoRetorcido(Obra o, int x, int z) {
        int h = 7 + o.r.nextInt(5);
        int cx = x, cz = z;
        for (int y = SUELO + 1; y <= SUELO + h; y++) {
            o.set(cx, y, cz, y < SUELO + 3 ? Blocks.MANGROVE_ROOTS : Blocks.DARK_OAK_LOG);
            if (o.r.nextFloat() < 0.35F) cx += o.r.nextInt(3) - 1;
            if (o.r.nextFloat() < 0.35F) cz += o.r.nextInt(3) - 1;
            o.set(cx, y, cz, Blocks.DARK_OAK_LOG);
        }
        for (int i = 0; i < 3; i++) {
            int y = SUELO + h - o.r.nextInt(3);
            int ddx = o.r.nextInt(3) - 1, ddz = o.r.nextInt(3) - 1;
            for (int k = 1; k <= 3; k++) o.set(cx + ddx * k, y + (k > 1 ? 1 : 0), cz + ddz * k, Blocks.DARK_OAK_FENCE);
        }
        o.caja(cx + 1, SUELO + h - 4, cz, cx + 1, SUELO + h - 1, cz, Blocks.IRON_CHAIN);
    }
}
