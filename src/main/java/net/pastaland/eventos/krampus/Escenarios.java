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
    public static final int VERSION = 5; // 5: chimenea con fogata (no quema la casa) y puertas desde el rellano de arriba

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
        // Un trineo roto y regalos reventados en el jardín.
        o.set(8, SUELO + 1, -10, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.EAST, false));
        o.set(9, SUELO + 1, -10, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.WEST, true));
        o.set(10, SUELO + 1, -10, Blocks.RED_WOOL);
        o.set(-10, SUELO + 1, -2, Blocks.RED_WOOL).set(-11, SUELO + 1, -1, Blocks.GREEN_WOOL);
        o.set(-10, SUELO + 2, -2, Blocks.REDSTONE_WIRE);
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

    private static void casa(Obra o) {
        BlockState muro = b(Blocks.PALE_OAK_PLANKS);
        BlockState viga = b(Blocks.DARK_OAK_LOG);
        BlockState suelo = b(Blocks.DARK_OAK_PLANKS);
        // Cimientos, suelos y paredes.
        o.caja(-8, SUELO, -1, 8, SUELO, 12, Blocks.COBBLED_DEEPSLATE);
        o.caja(-7, SUELO + 1, 1, 7, SUELO + 1, 11, suelo);         // suelo planta baja (y=65)
        o.aire(-7, SUELO + 2, 1, 7, 74, 11);
        o.paredes(-8, SUELO + 1, 0, 8, 74, 12, muro);
        o.caja(-7, 70, 1, 7, 70, 11, suelo);                        // suelo primer piso
        o.caja(-7, 75, 1, 7, 75, 11, b(Blocks.SPRUCE_PLANKS));      // suelo del desván
        for (int[] c : new int[][]{{-8, 0}, {8, 0}, {-8, 12}, {8, 12}}) o.caja(c[0], SUELO + 1, c[1], c[0], 74, c[1], viga);
        for (int x = -8; x <= 8; x++) {
            o.set(x, 70, 0, b(Blocks.STRIPPED_DARK_OAK_LOG)).set(x, 70, 12, b(Blocks.STRIPPED_DARK_OAK_LOG));
        }
        // Tejado a dos aguas (cumbrera a lo largo de X) con alero y nieve.
        for (int i = 0; i <= 7; i++) {
            int y = 75 + i;
            int zn = -1 + i, zs = 13 - i;
            for (int x = -9; x <= 9; x++) {
                if (zn < zs) {
                    o.set(x, y, zn, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.SOUTH, false));
                    o.set(x, y, zs, Obra.escalon(Blocks.DEEPSLATE_TILE_STAIRS, Direction.NORTH, false));
                } else {
                    o.set(x, y, zn, Blocks.DEEPSLATE_TILE_SLAB);
                    o.set(x, y + 1, zn, Obra.nieve(2));
                }
            }
            // Hastiales.
            for (int z = zn + 1; z < zs; z++) {
                o.set(-8, y, z, muro);
                o.set(8, y, z, muro);
            }
            if (y > 75) o.aire(-7, y, zn + 1, 7, y, zs - 1);
        }
        // Ventanas (algunas rotas).
        for (int[] v : new int[][]{{-6, 0}, {-5, 0}, {5, 0}, {6, 0}, {-6, 12}, {-5, 12}, {5, 12}, {6, 12}}) {
            o.caja(v[0], 67, v[1], v[0], 68, v[1], Blocks.GLASS_PANE);
            o.caja(v[0], 72, v[1], v[0], 73, v[1], Blocks.GLASS_PANE);
        }
        for (int z : new int[]{3, 9}) {
            o.caja(-8, 67, z, -8, 68, z, Blocks.GLASS_PANE).caja(8, 67, z, 8, 68, z, Blocks.GLASS_PANE);
            o.caja(-8, 72, z, -8, 73, z, Blocks.GLASS_PANE).caja(8, 72, z, 8, 73, z, Blocks.GLASS_PANE);
        }
        o.set(-5, 68, 0, Blocks.AIR).set(6, 73, 12, Blocks.AIR).set(-8, 72, 9, Blocks.AIR);
        o.set(0, 73, 0, b(Blocks.GLASS_PANE));
        o.set(0, 74, 0, muro);
        o.set(0, 80, 6, b(Blocks.GLASS_PANE));
        // Puerta y porche.
        o.puerta(0, 66, 0, Blocks.DARK_OAK_DOOR, Direction.SOUTH);
        o.caja(-4, SUELO + 1, -3, 4, SUELO + 1, -1, Blocks.SPRUCE_SLAB);
        o.aire(-4, SUELO + 2, -3, 4, 69, -1);
        for (int x : new int[]{-4, 4}) o.caja(x, SUELO + 2, -3, x, 69, -3, Blocks.DARK_OAK_FENCE);
        o.caja(-5, 70, -4, 5, 70, -1, Blocks.DARK_OAK_SLAB);
        for (int x = -4; x <= 4; x++) {
            if (Math.abs(x) <= 1) continue;
            o.set(x, SUELO + 2, -3, Blocks.DARK_OAK_FENCE);
        }
        o.set(0, SUELO + 1, -4, Blocks.SPRUCE_SLAB);
        // Luces de Navidad en el alero (velas de colores, algunas apagadas).
        Block[] colores = {Blocks.RED_CANDLE, Blocks.GREEN_CANDLE, Blocks.BLUE_CANDLE, Blocks.YELLOW_CANDLE};
        for (int x = -5; x <= 5; x++) {
            Block c = colores[(x + 5) % 4];
            BlockState vela = Obra.velas(c, 1);
            if (o.r.nextFloat() < 0.3F) vela = vela.setValue(BlockStateProperties.LIT, false);
            o.set(x, 71, -4, vela);
        }
        // Corona marchita en la puerta y una cruz de sangre.
        o.set(0, 69, -1, Blocks.DEAD_BRAIN_CORAL_FAN);
        o.set(-1, 66, -2, Blocks.REDSTONE_WIRE).set(-1, 66, -3, Blocks.REDSTONE_WIRE).set(0, 66, -2, Blocks.REDSTONE_WIRE);

        // ---- Planta baja ----
        // Tabiques: salón (oeste) | pasillo con escalera | cocina-comedor (este).
        o.caja(-1, 66, 1, -1, 69, 11, muro).aire(-1, 66, 3, -1, 67, 3);
        o.caja(2, 66, 1, 2, 69, 11, muro).aire(2, 66, 3, 2, 67, 3);
        // Escalera al primer piso (sube hacia el sur, entre x=0 y x=1).
        for (int i = 0; i < 4; i++) {
            o.set(0, 66 + i, 6 + i, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
            o.set(1, 66 + i, 6 + i, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
            o.caja(0, 65 + 1, 6 + i + 1, 1, 66 + i, 6 + i + 1, suelo);
        }
        o.aire(0, 70, 5, 1, 70, 9);
        o.set(0, 70, 10, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
        o.set(1, 70, 10, Obra.escalon(Blocks.DARK_OAK_STAIRS, Direction.SOUTH, false));
        // Salón: chimenea en la pared oeste.
        o.caja(-11, SUELO + 1, 4, -9, 86, 8, Blocks.BRICKS);
        o.caja(-8, 66, 4, -8, 69, 8, Blocks.BRICKS);
        o.aire(-10, 66, 5, -8, 67, 7);
        o.caja(-10, 65, 5, -9, 65, 7, Blocks.NETHERRACK);
        // Fogata y no fuego suelto: el fuego se propaga a la madera y quemaba la casa.
        o.set(-9, 66, 6, Obra.encendido(Blocks.CAMPFIRE));
        o.set(-7, 68, 5, Blocks.DARK_OAK_SLAB).set(-7, 68, 6, Blocks.DARK_OAK_SLAB).set(-7, 68, 7, Blocks.DARK_OAK_SLAB);
        o.set(-7, 69, 5, Obra.velas(Blocks.RED_CANDLE, 3)).set(-7, 69, 7, Obra.velas(Blocks.WHITE_CANDLE, 2));
        o.caja(-10, 87, 5, -10, 87, 7, Blocks.AIR);
        o.set(-10, 87, 6, Blocks.CAMPFIRE);
        // Calcetines colgados de la chimenea.
        o.set(-7, 67, 4, Blocks.RED_WALL_BANNER.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        // Sofá y sillones mirando a la chimenea, alfombra manchada.
        o.caja(-6, 66, 2, -2, 66, 10, Blocks.AIR);
        o.caja(-6, 65, 3, -3, 65, 9, Blocks.RED_WOOL);
        for (int z = 5; z <= 7; z++) o.set(-3, 66, z, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
        o.set(-5, 66, 2, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.NORTH, true));  // sillón volcado
        o.set(-4, 66, 9, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.SOUTH, false));
        o.set(-6, 66, 4, Blocks.REDSTONE_WIRE).set(-5, 66, 4, Blocks.REDSTONE_WIRE).set(-5, 66, 5, Blocks.REDSTONE_WIRE);
        // Árbol de Navidad seco en la esquina.
        o.set(-4, 66, 10, Blocks.SPRUCE_LOG);
        o.caja(-5, 67, 9, -3, 67, 11, Obra.hojas(Blocks.SPRUCE_LEAVES));
        o.set(-4, 68, 9, Obra.hojas(Blocks.SPRUCE_LEAVES)).set(-5, 68, 10, Obra.hojas(Blocks.SPRUCE_LEAVES))
                .set(-3, 68, 10, Obra.hojas(Blocks.SPRUCE_LEAVES)).set(-4, 68, 10, Blocks.SPRUCE_LOG).set(-4, 68, 11, Obra.hojas(Blocks.SPRUCE_LEAVES));
        o.set(-4, 69, 10, Obra.hojas(Blocks.SPRUCE_LEAVES));
        o.set(-3, 67, 10, Blocks.AIR).set(-5, 67, 11, Blocks.AIR);
        o.set(-6, 66, 10, Blocks.RED_WOOL).set(-6, 66, 11, Blocks.GREEN_CARPET).set(-2, 66, 11, Blocks.BLUE_WOOL);
        // Cocina y comedor.
        o.caja(4, 66, 4, 5, 66, 6, Obra.losaArriba(Blocks.DARK_OAK_SLAB));
        o.set(4, 67, 5, Blocks.CAKE.defaultBlockState().setValue(BlockStateProperties.BITES, 5));
        o.set(5, 67, 4, Obra.velas(Blocks.BLACK_CANDLE, 2)).set(5, 67, 6, Obra.velas(Blocks.RED_CANDLE, 1));
        o.set(3, 66, 5, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.WEST, false));
        o.set(6, 66, 4, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.EAST, false));
        o.set(6, 66, 6, Obra.escalon(Blocks.SPRUCE_STAIRS, Direction.NORTH, true));
        for (int z = 7; z <= 11; z++) o.set(7, 66, z, z % 2 == 0 ? Obra.mira(Blocks.SMOKER, Direction.WEST) : b(Blocks.BARREL));
        o.set(7, 66, 9, Obra.encendido(Blocks.FURNACE).setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.WEST));
        o.set(6, 66, 11, Blocks.CAULDRON).set(5, 66, 11, Blocks.BARREL);
        o.set(6, 66, 9, Obra.losaArriba(Blocks.POLISHED_DEEPSLATE_SLAB));
        o.set(5, 66, 8, Blocks.REDSTONE_WIRE).set(4, 66, 8, Blocks.REDSTONE_WIRE).set(4, 66, 9, Blocks.REDSTONE_WIRE);
        // Telarañas y lámparas que parpadean.
        for (int[] t : new int[][]{{-7, 69, 1}, {7, 69, 1}, {-7, 69, 11}, {3, 69, 11}, {-2, 69, 1}, {7, 74, 11}, {-7, 74, 1},
                {-3, 74, 11}, {3, 74, 1}, {-6, 79, 6}, {6, 78, 4}, {0, 81, 6}, {-2, 76, 9}}) {
            o.set(t[0], t[1], t[2], Blocks.COBWEB);
        }
        for (int[] l : new int[][]{{-4, 70, 6}, {5, 70, 6}, {-4, 75, 6}, {5, 75, 6}, {0, 75, 3}}) {
            o.set(l[0], l[1], l[2], Obra.encendido(Blocks.WAXED_OXIDIZED_COPPER_BULB));
            LAMPARAS.add(new BlockPos(l[0], l[1], l[2]));
        }
        o.set(0, 69, 2, Obra.colgando(Blocks.SOUL_LANTERN));
        o.set(0, 68, 2, Blocks.AIR);

        // ---- Primer piso ----
        o.caja(-1, 71, 1, -1, 74, 11, muro).aire(-1, 71, 4, -1, 72, 4);
        o.caja(2, 71, 1, 2, 74, 11, muro).aire(2, 71, 4, 2, 72, 4);
        o.caja(0, 71, 10, 1, 74, 10, Blocks.AIR);
        // La escalera llega al rellano sur (z=10-11) y el hueco la separa de las puertas del norte:
        // puertas también desde el rellano a los dos cuartos.
        o.aire(-1, 71, 10, -1, 72, 10).aire(2, 71, 10, 2, 72, 10);
        o.aire(-2, 71, 10, -2, 72, 10).aire(3, 71, 10, 3, 72, 10);
        // Cuarto de los niños (oeste): dos camas, juguetes y una caja con algo dentro.
        o.cama(-7, 71, 2, Blocks.RED_BED, Direction.SOUTH);
        o.cama(-7, 71, 8, Blocks.BLUE_BED, Direction.NORTH);
        o.set(-6, 71, 2, Blocks.AIR);
        o.set(-2, 71, 6, Obra.mira(Blocks.CHEST, Direction.WEST));
        o.set(-3, 71, 10, Obra.mira(Blocks.CARVED_PUMPKIN, Direction.NORTH));
        o.set(-5, 71, 5, Blocks.WHITE_CARPET).set(-4, 71, 5, Blocks.WHITE_CARPET).set(-5, 71, 6, Blocks.RED_CARPET);
        o.set(-4, 71, 7, Blocks.REDSTONE_WIRE).set(-3, 71, 7, Blocks.REDSTONE_WIRE).set(-3, 71, 8, Blocks.REDSTONE_WIRE);
        o.set(-7, 71, 5, Obra.velas(Blocks.WHITE_CANDLE, 1));
        // Dormitorio (este): cama, armario y un espejo roto.
        o.cama(6, 71, 9, Blocks.WHITE_BED, Direction.SOUTH);
        o.caja(7, 71, 2, 7, 73, 3, Blocks.BARREL);
        o.set(3, 71, 11, Obra.mira(Blocks.CARVED_PUMPKIN, Direction.NORTH));
        o.set(5, 71, 5, Blocks.REDSTONE_WIRE).set(5, 71, 4, Blocks.REDSTONE_WIRE);
        // Escalera de mano al desván.
        for (int y = 71; y <= 75; y++) o.set(0, y, 1, Obra.mira(Blocks.LADDER, Direction.SOUTH));
        o.set(0, 70, 1, Obra.mira(Blocks.LADDER, Direction.SOUTH));
        o.set(0, 70, 1, suelo);

        // ---- Desván ----
        o.set(0, 75, 1, Obra.mira(Blocks.LADDER, Direction.SOUTH));
        for (int[] c : new int[][]{{-5, 81, 6}, {3, 81, 6}, {-2, 81, 6}}) {
            o.caja(c[0], c[1] - 3, c[2], c[0], c[1], c[2], Blocks.IRON_CHAIN);
        }
        o.set(-5, 77, 6, Blocks.IRON_BARS).set(-5, 76, 6, Blocks.SKELETON_SKULL);
        o.caja(4, 76, 5, 6, 76, 7, Blocks.BROWN_WOOL);   // el saco del Krampus
        o.set(5, 77, 6, Blocks.BROWN_WOOL);
        o.set(-3, 76, 4, Blocks.BARREL).set(-3, 76, 8, Blocks.CHEST);
        o.set(2, 76, 8, Obra.velas(Blocks.RED_CANDLE, 4));
        o.set(-6, 76, 8, Blocks.BONE_BLOCK);
        o.set(1, 76, 3, Blocks.REDSTONE_WIRE).set(2, 76, 4, Blocks.REDSTONE_WIRE);

        // Luz tenue para que se vea algo (bloques de luz invisibles).
        for (int[] l : new int[][]{{-4, 68, 3}, {5, 68, 9}, {0, 68, 4}, {-4, 73, 5}, {5, 73, 5}, {0, 73, 6}, {0, 77, 6}, {-4, 77, 6}, {4, 77, 6}}) {
            o.set(l[0], l[1], l[2], Obra.luz(3));
        }
    }

    private static void cobertizo(Obra o) {
        o.caja(12, SUELO + 1, 7, 17, SUELO + 1, 12, Blocks.SPRUCE_PLANKS);
        o.paredes(12, SUELO + 2, 7, 17, SUELO + 4, 12, b(Blocks.DARK_OAK_PLANKS));
        o.aire(13, SUELO + 2, 8, 16, SUELO + 4, 11);
        o.caja(11, SUELO + 5, 6, 18, SUELO + 5, 13, Blocks.SPRUCE_SLAB);
        o.caja(11, SUELO + 6, 6, 18, SUELO + 6, 13, Obra.nieve(3));
        o.puerta(12, SUELO + 2, 9, Blocks.SPRUCE_DOOR, Direction.EAST);
        o.set(16, SUELO + 2, 11, Blocks.BARREL).set(16, SUELO + 2, 8, Blocks.ANVIL);
        o.set(13, SUELO + 4, 10, Obra.colgando(Blocks.LANTERN));
        o.set(15, SUELO + 2, 8, Blocks.REDSTONE_WIRE);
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
