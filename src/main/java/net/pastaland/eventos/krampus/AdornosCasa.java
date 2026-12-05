package net.pastaland.eventos.krampus;

import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * La decoración de la Pesadilla hecha con los modelos 3D del paquete de recursos del servidor (y, para quien no lo
 * tiene, una versión de bloques de cada adorno):
 * <ul>
 *   <li>En la casa: guirnaldas de bombillas en aleros, porche y torre, bolas y estrella en el árbol, regalos, la
 *   corona de la puerta, el gorro abandonado en la mecedora, el saco del desván, el reno helado, el trineo volcado,
 *   el reloj de pie, un cuadro en la escalera, muñecos viejos y una cuna que se mece sola en el desván, y el catalejo
 *   del mirador.</li>
 *   <li>Ventanas que brillan por dentro con luz cálida: se encienden una a una cuando llega alguien, parpadean y se
 *   apagan con los apagones.</li>
 *   <li>En la guarida: el botín robado junto al trono del Krampus (regalos, saco, cuernos), que estalla al vencerle.</li>
 * </ul>
 * Son entidades de exhibición temporales: se crean y se quitan con cada escenario.
 */
final class AdornosCasa {

    private AdornosCasa() {
    }

    private static final List<Entity> TODO = new ArrayList<>();
    private static final List<Display> LUCES = new ArrayList<>();
    private static final List<Display.BlockDisplay> VENTANAS = new ArrayList<>();
    private static final List<Display.BlockDisplay> CUNA = new ArrayList<>();
    /** Bloque de luz invisible detrás de cada ventana (o null si no había aire), mismo orden que VENTANAS. */
    private static final List<BlockPos> LUZ_VENTANA = new ArrayList<>();
    private static ServerLevel nivel;
    private static final List<Entity> GUARIDA = new ArrayList<>();
    private static final int[] APAGADA_HASTA = new int[512];
    private static boolean encendidas = true;
    private static int ventanasEncendidas;
    private static int encenderHasta = -1, encenderDesde;
    private static int t;

    private static final Block[] COLOR_BOLA = {Blocks.RED_CONCRETE, Blocks.LIME_CONCRETE, Blocks.BLUE_CONCRETE,
            Blocks.YELLOW_CONCRETE, Blocks.MAGENTA_CONCRETE, Blocks.ORANGE_CONCRETE};
    private static final Block[][] COLOR_REGALO = {{Blocks.RED_WOOL, Blocks.YELLOW_WOOL}, {Blocks.GREEN_WOOL, Blocks.RED_WOOL},
            {Blocks.BLUE_WOOL, Blocks.WHITE_WOOL}, {Blocks.PURPLE_WOOL, Blocks.YELLOW_WOOL}, {Blocks.WHITE_WOOL, Blocks.RED_WOOL}};

    /**
     * Huecos de las ventanas: {x1, y1, z1, x2, y2, z2, nx, nz}, con (nx, nz) hacia dentro de la casa. Detrás de cada
     * una va un panel de luz cálida.
     */
    private static final int[][] HUECOS = {
            // Fachada (z = 0) y trasera (z = 12), dos pisos.
            {-6, 67, 0, -5, 68, 0, 0, 1}, {5, 67, 0, 6, 68, 0, 0, 1}, {-6, 72, 0, -5, 73, 0, 0, 1}, {5, 72, 0, 6, 73, 0, 0, 1},
            {-1, 72, 0, 1, 73, 0, 0, 1},
            {-6, 67, 12, -5, 68, 12, 0, -1}, {5, 67, 12, 6, 68, 12, 0, -1}, {-6, 72, 12, -5, 73, 12, 0, -1},
            {5, 72, 12, 6, 73, 12, 0, -1}, {0, 72, 12, 1, 73, 12, 0, -1},
            // Costados.
            {8, 67, 3, 8, 68, 4, -1, 0}, {8, 72, 3, 8, 73, 4, -1, 0}, {8, 72, 9, 8, 73, 10, -1, 0},
            {-8, 67, 9, -8, 68, 10, 1, 0}, {-8, 72, 9, -8, 73, 10, 1, 0}, {-8, 67, 2, -8, 68, 3, 1, 0}, {-8, 72, 2, -8, 73, 3, 1, 0},
            // Buhardillas, hastial de la entrada y ventanas redondas del desván.
            {-6, 77, 1, -4, 77, 1, 0, 1}, {4, 77, 1, 6, 77, 1, 0, 1}, {0, 76, -1, 0, 76, -1, 0, 1},
            {-8, 76, 5, -8, 78, 7, 1, 0}, {8, 76, 5, 8, 78, 7, -1, 0},
            // Torre: una por cara y piso, y el mirador.
            {10, 67, -2, 10, 68, -2, 0, 1}, {12, 67, 0, 12, 68, 0, -1, 0}, {10, 72, -2, 10, 73, -2, 0, 1}, {12, 72, 0, 12, 73, 0, -1, 0},
            {10, 72, 2, 10, 73, 2, 0, -1}, {10, 77, -2, 10, 78, -2, 0, 1}, {12, 77, 0, 12, 78, 0, -1, 0}, {10, 77, 2, 10, 78, 2, 0, -1},
            {9, 81, -2, 11, 82, -2, 0, 1}, {12, 81, -1, 12, 82, 1, -1, 0}, {9, 81, 2, 11, 82, 2, 0, -1}, {8, 81, -1, 8, 82, 1, 1, 0}};

    // =================================================================================================
    //  Casa
    // =================================================================================================

    static void crear(ServerLevel l) {
        quitar();
        nivel = l;
        RandomSource r = RandomSource.create(1225);
        encendidas = true;

        // ---- Guirnaldas de luces ----
        guirnalda(l, new Vec3(-9.6, 74.45, -1.25), new Vec3(7.6, 74.45, -1.25), 0.5, 0.18);      // alero delantero
        guirnalda(l, new Vec3(-5.6, 69.75, -4.7), new Vec3(5.6, 69.75, -4.7), 0.5, 0.15);        // porche
        guirnalda(l, new Vec3(-3.7, 74.55, -2.15), new Vec3(-0.05, 78.0, -2.15), 0.45, 0.06);    // hastial de la entrada
        guirnalda(l, new Vec3(0.05, 78.0, -2.15), new Vec3(3.7, 74.55, -2.15), 0.45, 0.06);
        guirnalda(l, new Vec3(-9.6, 74.45, 13.25), new Vec3(9.6, 74.45, 13.25), 0.6, 0.18);      // alero trasero
        for (int x : new int[]{-4, 4}) {                                                           // barandas del porche
            guirnalda(l, new Vec3(x + 0.5, 66.7, -3.6), new Vec3(x + 0.5, 66.7, -0.6), 0.5, 0.05);
        }
        // Alrededor del alero de la torre.
        guirnalda(l, new Vec3(6.7, 84.3, -3.35), new Vec3(13.3, 84.3, -3.35), 0.5, 0.12);
        guirnalda(l, new Vec3(13.35, 84.3, -3.3), new Vec3(13.35, 84.3, 3.3), 0.5, 0.12);
        guirnalda(l, new Vec3(13.3, 84.3, 3.35), new Vec3(6.7, 84.3, 3.35), 0.5, 0.12);

        // ---- Ventanas con luz cálida por dentro (empiezan apagadas: se encienden al llegar alguien) ----
        for (int[] h : HUECOS) {
            float sx = h[3] - h[0] + 1, sy = h[4] - h[1] + 1, sz = h[5] - h[2] + 1;
            Vec3 c = new Vec3((h[0] + h[3] + 1) / 2.0 + h[6] * 0.22, (h[1] + h[4] + 1) / 2.0, (h[2] + h[5] + 1) / 2.0 + h[7] * 0.22);
            Vector3f tam = h[6] == 0 ? new Vector3f(sx - 0.1F, sy - 0.1F, 0.02F) : new Vector3f(0.02F, sy - 0.1F, sz - 0.1F);
            Display.BlockDisplay v = poner(l, Piezas.bloque(l, c, Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), new Vector3f(), tam, new Quaternionf(), false));
            v.setBrightnessOverride(new Brightness(0, 0));
            VENTANAS.add(v);
            // Luz de verdad dentro del cuarto, delante de la ventana (solo si hay aire): ilumina el suelo y las paredes.
            BlockPos dentro = new BlockPos((h[0] + h[3]) / 2 + h[6], h[1], (h[2] + h[5]) / 2 + h[7]);
            LUZ_VENTANA.add(l.getBlockState(dentro).isAir() ? dentro : null);
        }
        ventanasEncendidas = 0;
        encenderHasta = -1;

        // ---- Árbol del salón: bolas en las ramas y la estrella arriba ----
        Set<BlockPos> ramas = new HashSet<>();
        for (int x = -6; x <= -2; x++) for (int z = 9; z <= 11; z++) {
            boolean esquina = (x == -6 || x == -2) && (z == 9 || z == 11);
            if (!esquina && !(x == -4 && z == 10)) ramas.add(new BlockPos(x, 67, z));
        }
        for (int x = -5; x <= -3; x++) for (int z = 10; z <= 11; z++) if (!(x == -4 && z == 10)) ramas.add(new BlockPos(x, 68, z));
        ramas.add(new BlockPos(-4, 68, 9));
        ramas.add(new BlockPos(-4, 69, 11));
        int k = 0;
        for (BlockPos p : ramas) {
            for (Direction d : new Direction[]{Direction.NORTH, Direction.EAST, Direction.WEST}) {
                BlockPos v = p.relative(d);
                if (ramas.contains(v) || v.getX() < -7 || v.getX() > -2 || r.nextFloat() > 0.6F) continue;
                Vec3 c = Vec3.atCenterOf(p).add(d.getStepX() * 0.56, r.nextFloat() * 0.5 - 0.3, d.getStepZ() * 0.56);
                int color = k++ % 6;
                poner(l, Piezas.modelo(l, c, "bola_" + color, new Vector3f(), new Quaternionf(), 0.3F, false))
                        .setBrightnessOverride(new Brightness(11, 11));
                alt(l, c, COLOR_BOLA[color], new Vector3f(), new Vector3f(0.16F), new Quaternionf(), false).setBrightnessOverride(new Brightness(11, 11));
            }
        }
        Display.ItemDisplay estrella = poner(l, Piezas.modelo(l, new Vec3(-3.5, 69.0, 10.5), "estrella",
                new Vector3f(0, 0.28F, 0), new Quaternionf(), 0.5F, true));
        estrella.setGlowingTag(true);
        estrella.setGlowColorOverride(0xFFD54A);
        alt(l, new Vec3(-3.5, 69.0, 10.5), Blocks.GOLD_BLOCK, new Vector3f(0, 0.2F, 0), new Vector3f(0.28F),
                new Quaternionf().rotateXYZ(0.6F, 0.8F, 0.6F), true);

        // ---- Regalos: bajo el árbol, en el porche, en el cuarto de los niños, en la torre y reventados en el jardín ----
        double[][] regalos = {
                {-5.55, 66, 9.35, 0.55}, {-2.55, 66, 9.45, 0.5}, {-5.45, 66, 11.35, 0.6}, {-2.6, 66, 11.3, 0.45}, {-6.4, 66, 10.4, 0.42},
                {1.4, 66, -1.45, 0.55}, {-1.35, 66, -1.4, 0.45},
                {-4.5, 71, 3.6, 0.5}, {-6.2, 71, 6.5, 0.42}, {-3.5, 71, 9.4, 0.48}, {11.4, 71, 0.4, 0.45},
                {-10.4, 65.05, -2.4, 0.7}, {-11.4, 65.05, -0.9, 0.55}, {8.6, 65.1, -8.5, 0.6}, {11.6, 65.1, -9.6, 0.5}};
        for (int i = 0; i < regalos.length; i++) {
            double[] g = regalos[i];
            Quaternionf giro = new Quaternionf().rotateY(r.nextFloat() * Mth.TWO_PI);
            if (i >= 11) giro.rotateZ((r.nextFloat() - 0.5F) * 0.9F);            // los del jardín, tirados
            regalo(l, new Vec3(g[0], g[1], g[2]), i % 5, (float) g[3], giro, TODO);
        }

        // ---- El trineo volcado en el jardín y un reno helado que mira la casa ----
        Quaternionf giroTrineo = new Quaternionf().rotateY(-1.1F).rotateZ(0.55F);
        poner(l, Piezas.modelo(l, new Vec3(10.0, 65.0, -10.5), "trineo", new Vector3f(0, 0.55F, 0), giroTrineo, 1.4F, false));
        alt(l, new Vec3(10.0, 65.0, -10.5), Blocks.RED_TERRACOTTA, new Vector3f(0, 0.45F, 0), new Vector3f(1.1F, 0.6F, 2.0F), giroTrineo, false);
        alt(l, new Vec3(10.0, 65.0, -10.5), Blocks.GOLD_BLOCK, new Vector3f(0, 0.05F, 0), new Vector3f(1.2F, 0.12F, 2.3F), giroTrineo, false);
        Display.ItemDisplay reno = poner(l, Piezas.modelo(l, new Vec3(11.5, 65.1, 2.5), "reno_b", new Vector3f(0, 0.42F, 0),
                new Quaternionf().rotateY(-Mth.HALF_PI).rotateX(0.12F), 1.1F, false));
        reno.setBrightnessOverride(new Brightness(4, 6));

        // ---- Desván: el saco del Krampus, muñecos viejos y la cuna que se mece sola ----
        Quaternionf giroSaco = new Quaternionf().rotateY(0.6F).rotateZ(0.15F);
        poner(l, Piezas.modelo(l, new Vec3(2.9, 76.0, 7.4), "saco_papanoel", new Vector3f(0, 0.55F, 0), giroSaco, 1.1F, false));
        alt(l, new Vec3(2.9, 76.0, 7.4), Blocks.BROWN_WOOL, new Vector3f(0, 0.45F, 0), new Vector3f(0.8F, 0.9F, 0.7F), giroSaco, false);
        for (int i = 0; i < 3; i++) muneco(l, new Vec3(-6.35, 77.0, 8.2 + i * 0.6), i);
        cuna(l, new Vec3(-4.5, 76.0, 2.5));

        // ---- El gorro de Papá Noel, abandonado en la mecedora del porche ----
        Quaternionf giroGorro = new Quaternionf().rotateY(0.9F).rotateX(0.5F);
        poner(l, Piezas.modelo(l, new Vec3(-2.5, 66.5, -1.5), "gorro_navidad", new Vector3f(0, 0.2F, 0), giroGorro, 0.55F, false));
        alt(l, new Vec3(-2.5, 66.5, -1.5), Blocks.RED_WOOL, new Vector3f(0, 0.12F, 0), new Vector3f(0.32F, 0.22F, 0.32F), giroGorro, false);
        // ...y el de duende en la cama del cuarto de los niños.
        poner(l, Piezas.modelo(l, new Vec3(-6.5, 71.6, 8.5), "gorro_duende", new Vector3f(0, 0.2F, 0),
                new Quaternionf().rotateY(2.2F).rotateZ(1.2F), 0.5F, false));

        // ---- Corona en la puerta: ramitas de abeto en círculo con bolas rojas ----
        Vec3 centro = new Vec3(0.5, 68.45, -0.06);
        for (int i = 0; i < 14; i++) {
            float a = i * Mth.TWO_PI / 14;
            Vec3 p = centro.add(Mth.cos(a) * 0.3, Mth.sin(a) * 0.3, 0);
            poner(l, Piezas.bloque(l, p, Obra.hojas(Blocks.SPRUCE_LEAVES), new Vector3f(),
                    new Vector3f(0.2F, 0.2F, 0.08F), new Quaternionf().rotateZ(a), false));
            if (i % 3 == 0) {
                poner(l, Piezas.modelo(l, p.add(0, 0, -0.05), "bola_0", new Vector3f(), new Quaternionf(), 0.16F, false))
                        .setBrightnessOverride(new Brightness(9, 9));
                alt(l, p.add(0, 0, -0.06), Blocks.RED_CONCRETE, new Vector3f(), new Vector3f(0.09F), new Quaternionf(), false);
            }
        }

        // ---- Objetos: esfera del reloj, cuadro de la escalera, catalejo del mirador ----
        Display.ItemDisplay reloj = poner(l, Piezas.objeto(l, new Vec3(-5.96, 68.5, 11.5), new ItemStack(Items.CLOCK), new Vector3f(), 0.55F, 90F));
        reloj.setBrightnessOverride(new Brightness(6, 6));
        poner(l, Piezas.objeto(l, new Vec3(0.03, 68.6, 7.5), new ItemStack(Items.PAINTING), new Vector3f(), 1.1F, 90F));
        Display.ItemDisplay catalejo = poner(l, Piezas.objeto(l, new Vec3(9.5, 82.55, 1.3), new ItemStack(Items.SPYGLASS), new Vector3f(), 0.7F, 0F));
        catalejo.setTransformation(new Transformation(new Matrix4f().rotateY(0.8F).rotateZ(-0.5F).scale(0.7F)));
    }

    /** Un regalo 3D (y su versión de bloques: caja de lana con lazo cruzado). */
    private static void regalo(ServerLevel l, Vec3 pos, int tipo, float tam, Quaternionf giro, List<Entity> lista) {
        Display.ItemDisplay m = Piezas.modelo(l, pos, "regalo_" + tipo, new Vector3f(0, tam * 0.5F, 0), giro, tam, false);
        Piezas.anadir(l, m);
        lista.add(m);
        float c = tam * 0.8F;
        Vector3f off = new Vector3f(0, c * 0.5F, 0);
        Block[] col = COLOR_REGALO[tipo];
        Display.BlockDisplay caja = Piezas.sinPaquete(Piezas.bloque(l, pos, col[0].defaultBlockState(), off, new Vector3f(c), giro, false));
        Display.BlockDisplay lazo1 = Piezas.sinPaquete(Piezas.bloque(l, pos, col[1].defaultBlockState(), off, new Vector3f(c + 0.02F, c + 0.02F, c * 0.18F), giro, false));
        Display.BlockDisplay lazo2 = Piezas.sinPaquete(Piezas.bloque(l, pos, col[1].defaultBlockState(), off, new Vector3f(c * 0.18F, c + 0.02F, c + 0.02F), giro, false));
        for (Entity e : List.of(caja, lazo1, lazo2)) {
            Piezas.anadir(l, e);
            lista.add(e);
        }
    }

    /** Muñeco de trapo viejo sentado en la librería del desván: cuerpo de lana y cabeza de calabaza. */
    private static void muneco(ServerLevel l, Vec3 p, int i) {
        Block[] ropa = {Blocks.RED_WOOL, Blocks.BLUE_WOOL, Blocks.GREEN_WOOL};
        Quaternionf q = new Quaternionf().rotateY(-Mth.HALF_PI + (i - 1) * 0.3F).rotateZ((i - 1) * 0.15F);
        poner(l, Piezas.bloque(l, p, ropa[i].defaultBlockState(), new Vector3f(0, 0.14F, 0), new Vector3f(0.22F, 0.28F, 0.16F), q, false));
        poner(l, Piezas.bloque(l, p, Obra.mira(Blocks.CARVED_PUMPKIN, Direction.EAST), new Vector3f(0, 0.38F, 0), new Vector3f(0.2F), q, false));
        poner(l, Piezas.bloque(l, p, Blocks.WHITE_WOOL.defaultBlockState(), new Vector3f(0, 0.02F, 0.1F), new Vector3f(0.08F, 0.06F, 0.22F), q, false));
    }

    /** La cuna del desván (base, barandas y almohada): se mece sola (ver {@link #tickCuna}). */
    private static void cuna(ServerLevel l, Vec3 p) {
        Object[][] partes = {
                {Blocks.DARK_OAK_PLANKS, new Vector3f(0, 0.25F, 0), new Vector3f(0.9F, 0.12F, 0.55F)},
                {Blocks.DARK_OAK_PLANKS, new Vector3f(0, 0.45F, 0.27F), new Vector3f(0.9F, 0.35F, 0.05F)},
                {Blocks.DARK_OAK_PLANKS, new Vector3f(0, 0.45F, -0.27F), new Vector3f(0.9F, 0.35F, 0.05F)},
                {Blocks.DARK_OAK_PLANKS, new Vector3f(0.45F, 0.5F, 0), new Vector3f(0.05F, 0.5F, 0.55F)},
                {Blocks.DARK_OAK_PLANKS, new Vector3f(-0.45F, 0.5F, 0), new Vector3f(0.05F, 0.5F, 0.55F)},
                {Blocks.WHITE_WOOL, new Vector3f(0.3F, 0.36F, 0), new Vector3f(0.22F, 0.1F, 0.4F)},
                {Blocks.DARK_OAK_PLANKS, new Vector3f(0, 0.06F, 0), new Vector3f(1.0F, 0.06F, 0.12F)}};
        for (Object[] o : partes) {
            Display.BlockDisplay d = poner(l, Piezas.bloque(l, p, ((Block) o[0]).defaultBlockState(), (Vector3f) o[1], (Vector3f) o[2], new Quaternionf(), false));
            d.setTransformationInterpolationDuration(4);
            CUNA.add(d);
        }
        // Las partes se guardan con su desplazamiento original para poder girarlas juntas.
        CUNA_DATOS.clear();
        for (Object[] o : partes) CUNA_DATOS.add(new Vector3f[]{(Vector3f) o[1], (Vector3f) o[2]});
    }

    private static final List<Vector3f[]> CUNA_DATOS = new ArrayList<>();
    private static int sacudirHasta = -1;

    /** La cuna se mece con fuerza durante {@code ticks}. */
    static void sacudirCuna(int ticks) {
        sacudirHasta = t + ticks;
    }

    private static void tickCuna() {
        if (CUNA.isEmpty() || t % 4 != 0) return;
        boolean fuerte = t < sacudirHasta;
        float a = Mth.sin(t * (fuerte ? 0.22F : 0.09F)) * (fuerte ? 0.5F : 0.22F);
        Quaternionf q = new Quaternionf().rotateX(a);
        for (int i = 0; i < CUNA.size(); i++) {
            Vector3f off = new Vector3f(CUNA_DATOS.get(i)[0]).rotate(q);
            Vector3f tam = CUNA_DATOS.get(i)[1];
            Display.BlockDisplay d = CUNA.get(i);
            d.setTransformation(new Transformation(new Matrix4f().translate(off).rotate(q).scale(tam).translate(-0.5F, -0.5F, -0.5F)));
            d.setTransformationInterpolationDelay(0);
        }
    }

    /** Hilo de bolas brillantes de {@code a} a {@code b}, con una curva hacia abajo de {@code caida} entre ganchos. */
    private static void guirnalda(ServerLevel l, Vec3 a, Vec3 b, double paso, double caida) {
        double largo = a.distanceTo(b);
        int n = Math.max(1, (int) Math.round(largo / paso));
        double tramo = 2.0;                                   // distancia entre ganchos
        for (int i = 0; i <= n; i++) {
            double t = (double) i / n;
            double s = (t * largo) % tramo / tramo;            // posición dentro del tramo (0..1)
            Vec3 p = a.lerp(b, t).add(0, -caida * Math.sin(Math.PI * s), 0);
            int color = LUCES.size() % 6;
            LUCES.add(poner(l, Piezas.modelo(l, p, "bola_" + color, new Vector3f(), new Quaternionf(), 0.3F, true)));
            LUCES.add(alt(l, p, COLOR_BOLA[color], new Vector3f(), new Vector3f(0.13F), new Quaternionf(), true));
        }
    }

    private static <T extends Entity> T poner(ServerLevel l, T e) {
        Piezas.anadir(l, e);
        TODO.add(e);
        return e;
    }

    /** Versión de bloques de un adorno, solo para quien no tiene el paquete de recursos. */
    private static Display.BlockDisplay alt(ServerLevel l, Vec3 pos, Block b, Vector3f off, Vector3f tam, Quaternionf q, boolean brilla) {
        return poner(l, Piezas.sinPaquete(Piezas.bloque(l, pos, b.defaultBlockState(), off, tam, q, brilla)));
    }

    /** Las ventanas se van encendiendo una a una durante los próximos {@code ticks}. */
    static void encenderVentanas(int ticks) {
        if (ventanasEncendidas >= VENTANAS.size() || encenderHasta > t) return;
        encenderDesde = t;
        encenderHasta = t + Math.max(1, ticks);
    }

    /** Parpadeo de bombillas y ventanas, encendido progresivo de las ventanas y la cuna. */
    static void tick(int tick) {
        t = tick;
        tickCuna();
        if (!encendidas) return;
        if (encenderHasta >= 0 && ventanasEncendidas < VENTANAS.size()) {
            float f = Math.min(1F, (float) (t - encenderDesde) / (encenderHasta - encenderDesde));
            int hasta = Math.round(f * VENTANAS.size());
            while (ventanasEncendidas < hasta) {
                // Orden "aleatorio" pero fijo, para que no se enciendan en fila.
                // (el paso tiene que ser coprimo con el total: con 7 y 35 ventanas solo se encendían 5)
                int i = orden(ventanasEncendidas);
                VENTANAS.get(i).setBrightnessOverride(new Brightness(15, 15));
                luzVentana(i, true);
                ventanasEncendidas++;
            }
        }
        if (LUCES.isEmpty() || t % 5 != 0) return;
        RandomSource r = RandomSource.create(t * 31L);
        for (int i = 0; i < LUCES.size() && i < APAGADA_HASTA.length; i++) {
            if (APAGADA_HASTA[i] != 0 && t >= APAGADA_HASTA[i]) {
                APAGADA_HASTA[i] = 0;
                LUCES.get(i).setBrightnessOverride(new Brightness(15, 15));
            }
        }
        if (r.nextFloat() < 0.5F) {
            int i = r.nextInt(Math.min(LUCES.size(), APAGADA_HASTA.length));
            LUCES.get(i).setBrightnessOverride(new Brightness(2, 2));
            APAGADA_HASTA[i] = t + 10 + r.nextInt(40);
        }
        // Una ventana que titila de vez en cuando.
        if (ventanasEncendidas >= VENTANAS.size() && r.nextFloat() < 0.15F) {
            Display.BlockDisplay v = VENTANAS.get(r.nextInt(VENTANAS.size()));
            v.setBrightnessOverride(new Brightness(4, 4));
            PARPADEO.add(new Object[]{v, t + 4 + r.nextInt(8)});
        }
        PARPADEO.removeIf(o -> {
            if (t < (int) o[1]) return false;
            if (encendidas) ((Display) o[0]).setBrightnessOverride(new Brightness(15, 15));
            return true;
        });
    }

    private static final List<Object[]> PARPADEO = new ArrayList<>();

    private static int orden(int n) {
        int total = VENTANAS.size(), paso = 7;
        while (gcd(paso, total) != 1) paso++;
        return (n * paso) % total;
    }

    private static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    private static void luzVentana(int i, boolean on) {
        if (nivel == null || i >= LUZ_VENTANA.size() || LUZ_VENTANA.get(i) == null) return;
        BlockPos p = LUZ_VENTANA.get(i);
        BlockState s = nivel.getBlockState(p);
        if (on && s.isAir()) nivel.setBlock(p, Obra.luz(10), 2);
        else if (!on && s.is(Blocks.LIGHT)) nivel.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
    }

    /** Apagón (todas las luces fuera) o vuelta de la luz. */
    static void luces(boolean on) {
        encendidas = on;
        for (int i = 0; i < LUCES.size(); i++) {
            LUCES.get(i).setBrightnessOverride(on ? new Brightness(15, 15) : new Brightness(1, 1));
            if (i < APAGADA_HASTA.length) APAGADA_HASTA[i] = 0;
        }
        java.util.Set<Integer> yaEncendidas = new java.util.HashSet<>();
        for (int n = 0; n < ventanasEncendidas; n++) yaEncendidas.add(orden(n));
        for (int i = 0; i < VENTANAS.size(); i++) {
            boolean encendida = on && yaEncendidas.contains(i);
            VENTANAS.get(i).setBrightnessOverride(encendida ? new Brightness(15, 15) : new Brightness(0, 0));
            luzVentana(i, encendida);
        }
        PARPADEO.clear();
    }

    static void quitar() {
        for (int i = 0; i < LUZ_VENTANA.size(); i++) luzVentana(i, false);
        LUZ_VENTANA.clear();
        TODO.forEach(Piezas::quitar);
        TODO.clear();
        LUCES.clear();
        VENTANAS.clear();
        CUNA.clear();
        PARPADEO.clear();
        java.util.Arrays.fill(APAGADA_HASTA, 0);
    }

    // =================================================================================================
    //  Guarida: el botín junto al trono
    // =================================================================================================

    private static final List<Vec3> MONTONES = new ArrayList<>();

    static void guarida(ServerLevel l) {
        quitarGuarida();
        RandomSource r = RandomSource.create(666);
        Vec3 trono = Escenarios.TRONO;
        // Los cuernos del Krampus sobre el respaldo del trono.
        Quaternionf giro = new Quaternionf().rotationY((float) Math.PI);
        Display.ItemDisplay cuernos = Piezas.modelo(l, trono.add(0, 6.6, -1.2), "corona_krampus", new Vector3f(), giro, 3.2F, true);
        Piezas.anadir(l, cuernos);
        GUARIDA.add(cuernos);
        // El saco del Krampus, a reventar, junto al trono.
        Display.ItemDisplay saco = Piezas.modelo(l, trono.add(-2.6, 0, -0.3), "saco_papanoel", new Vector3f(0, 0.8F, 0),
                new Quaternionf().rotateY(0.5F), 1.6F, false);
        Piezas.anadir(l, saco);
        GUARIDA.add(saco);
        // Regalos robados amontonados a los dos lados.
        MONTONES.clear();
        for (int s : new int[]{-1, 1}) {
            for (int i = 0; i < 6; i++) {
                Vec3 p = trono.add(s * (2.4 + r.nextDouble() * 1.8), 0, -0.6 - r.nextDouble() * 2.6);
                if (i >= 4) p = p.add(0, 1, 0);
                regalo(l, p, (i + (s > 0 ? 2 : 0)) % 5, 0.5F + r.nextFloat() * 0.35F, new Quaternionf().rotateY(r.nextFloat() * Mth.TWO_PI), GUARIDA);
                MONTONES.add(p);
            }
        }
        // La última página del diario de Tomi y Lucía, clavada al pie de la escalinata.
        Display.TextDisplay pagina = Piezas.texto(l, new Vec3(0.5, 66.55, -27.35),
                net.minecraft.network.chat.Component.literal(SustosCasa.ULTIMA_PAGINA).withStyle(net.minecraft.ChatFormatting.DARK_GRAY, net.minecraft.ChatFormatting.ITALIC));
        pagina.setBillboardConstraints(Display.BillboardConstraints.FIXED);
        pagina.setBackgroundColor(0xF0EFE4C8);
        pagina.setTransformation(new Transformation(new Matrix4f().scale(0.45F)));
        pagina.setViewRange(0.5F);
        Piezas.anadir(l, pagina);
        GUARIDA.add(pagina);
    }

    /** Destellos del oro del botín, de vez en cuando. */
    static void tickGuarida(int tick) {
        if (GUARIDA.isEmpty() || tick % 30 != 0) return;
        Entity e = GUARIDA.get(0);
        if (!(e.level() instanceof ServerLevel l)) return;
        Vec3 c = Escenarios.TRONO;
        l.sendParticles(ParticleTypes.WAX_ON, c.x, c.y + 1, c.z - 1.5, 6, 3.5, 0.8, 1.2, 0);
    }

    /** Al vencer al Krampus, el botín robado estalla en chispas y vuelve volando a casa. */
    static void victoria(ServerLevel l) {
        Vec3 c = Escenarios.TRONO;
        l.playSound(null, BlockPos.containing(c), SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.MASTER, 3F, 0.9F);
        l.playSound(null, BlockPos.containing(c), SoundEvents.PLAYER_LEVELUP, SoundSource.MASTER, 2F, 0.6F);
        for (Vec3 p : MONTONES) {
            l.sendParticles(ParticleTypes.FIREWORK, p.x, p.y + 0.6, p.z, 25, 0.3, 0.3, 0.3, 0.15);
            l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.x, p.y + 0.6, p.z, 20, 0.3, 0.5, 0.3, 0.4);
        }
        // Los regalos desaparecen (vuelven con sus dueños).
        GUARIDA.removeIf(e -> {
            boolean regalo = e instanceof Display.ItemDisplay d && d.getItemStack().has(net.minecraft.core.component.DataComponents.ITEM_MODEL)
                    && String.valueOf(d.getItemStack().get(net.minecraft.core.component.DataComponents.ITEM_MODEL)).contains("regalo_")
                    || e instanceof Display.BlockDisplay;
            if (regalo) Piezas.quitar(e);
            return regalo;
        });
    }

    /**
     * La casa en paz tras vencer al Krampus: todas las luces y ventanas encendidas, la cuna quieta y los regalos
     * robados devueltos, amontonados alrededor del árbol del salón.
     */
    static void paz(ServerLevel l) {
        luces(true);
        sacudirHasta = -1;
        if (ventanasEncendidas < VENTANAS.size()) encenderVentanas(30);
        RandomSource r = RandomSource.create(2512);
        Vec3 a = Escenarios.ARBOL;
        double[][] sitios = {{-2.6, -1.9}, {-1.6, -2.1}, {-0.4, -2.2}, {0.7, -2.0}, {1.7, -1.8}, {2.4, -1.0}, {-2.4, -0.8},
                {-1.1, -2.9}, {0.2, -3.0}, {1.3, -2.8}};
        for (int i = 0; i < sitios.length; i++) {
            Vec3 p = a.add(sitios[i][0], 0, sitios[i][1]);
            regalo(l, p, i % 5, 0.45F + r.nextFloat() * 0.3F, new Quaternionf().rotateY(r.nextFloat() * Mth.TWO_PI), TODO);
            l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, p.x, p.y + 0.5, p.z, 6, 0.2, 0.3, 0.2, 0.2);
        }
    }

    static void quitarGuarida() {
        GUARIDA.forEach(Piezas::quitar);
        GUARIDA.clear();
        MONTONES.clear();
    }
}
