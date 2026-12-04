package net.pastaland.eventos.krampus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * La decoración navideña de la casa de la Pesadilla hecha con los modelos 3D del paquete de recursos del servidor:
 * guirnaldas de luces (bolas brillantes) en los aleros y el porche, bolas y estrella en el árbol del salón, regalos
 * bajo el árbol y en el cuarto de los niños, el saco en el desván, el gorro abandonado en la mecedora, la corona de
 * la puerta y el trineo volcado en el jardín.
 * <p>
 * Son entidades de exhibición temporales: se crean al presentar la casa y se quitan con ella. Las luces parpadean
 * de vez en cuando y se apagan con los apagones.
 */
final class AdornosCasa {

    private AdornosCasa() {
    }

    private static final List<Entity> TODO = new ArrayList<>();
    private static final List<Display.ItemDisplay> LUCES = new ArrayList<>();
    private static final int[] APAGADA_HASTA = new int[256];
    private static boolean encendidas = true;

    static void crear(ServerLevel l) {
        quitar();
        RandomSource r = RandomSource.create(1225);
        encendidas = true;

        // ---- Guirnaldas de luces ----
        guirnalda(l, new Vec3(-9.6, 74.45, -1.25), new Vec3(9.6, 74.45, -1.25), 0.5, 0.18);     // alero delantero
        guirnalda(l, new Vec3(-5.6, 69.75, -4.7), new Vec3(5.6, 69.75, -4.7), 0.5, 0.15);       // porche
        guirnalda(l, new Vec3(-3.7, 74.55, -2.15), new Vec3(-0.05, 78.0, -2.15), 0.45, 0.06);   // hastial de la entrada
        guirnalda(l, new Vec3(0.05, 78.0, -2.15), new Vec3(3.7, 74.55, -2.15), 0.45, 0.06);
        guirnalda(l, new Vec3(-9.6, 74.45, 13.25), new Vec3(9.6, 74.45, 13.25), 0.6, 0.18);     // alero trasero
        for (int x : new int[]{-4, 4}) {                                                          // barandas del porche
            guirnalda(l, new Vec3(x + 0.5, 66.7, -3.6), new Vec3(x + 0.5, 66.7, -0.6), 0.5, 0.05);
        }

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
                Display.ItemDisplay b = poner(l, Piezas.modelo(l, c, "bola_" + (k++ % 6), new Vector3f(), new Quaternionf(), 0.3F, false));
                b.setBrightnessOverride(new Brightness(11, 11));
            }
        }
        Display.ItemDisplay estrella = poner(l, Piezas.modelo(l, new Vec3(-3.5, 69.0, 10.5), "estrella",
                new Vector3f(0, 0.28F, 0), new Quaternionf(), 0.5F, true));
        estrella.setGlowingTag(true);
        estrella.setGlowColorOverride(0xFFD54A);

        // ---- Regalos: bajo el árbol, en el porche, en el cuarto de los niños y reventados en el jardín ----
        double[][] regalos = {
                {-5.55, 66, 9.35, 0.55}, {-2.55, 66, 9.45, 0.5}, {-5.45, 66, 11.35, 0.6}, {-2.6, 66, 11.3, 0.45}, {-6.4, 66, 10.4, 0.42},
                {1.4, 66, -1.45, 0.55}, {-1.35, 66, -1.4, 0.45},
                {-4.5, 71, 3.6, 0.5}, {-6.2, 71, 6.5, 0.42}, {-3.5, 71, 9.4, 0.48},
                {-10.4, 65.05, -2.4, 0.7}, {-11.4, 65.05, -0.9, 0.55}, {8.6, 65.1, -8.5, 0.6}, {11.6, 65.1, -9.6, 0.5}};
        for (int i = 0; i < regalos.length; i++) {
            double[] g = regalos[i];
            Quaternionf giro = new Quaternionf().rotateY(r.nextFloat() * Mth.TWO_PI);
            if (i >= 10) giro.rotateZ((r.nextFloat() - 0.5F) * 0.9F);            // los del jardín, tirados
            poner(l, Piezas.modelo(l, new Vec3(g[0], g[1], g[2]), "regalo_" + (i % 5),
                    new Vector3f(0, (float) g[3] * 0.5F, 0), giro, (float) g[3], false));
        }

        // ---- El trineo volcado en el jardín y un reno helado que mira la casa ----
        poner(l, Piezas.modelo(l, new Vec3(10.0, 65.0, -10.5), "trineo", new Vector3f(0, 0.55F, 0),
                new Quaternionf().rotateY(-1.1F).rotateZ(0.55F), 1.4F, false));
        Display.ItemDisplay reno = poner(l, Piezas.modelo(l, new Vec3(11.5, 65.1, 2.5), "reno_b", new Vector3f(0, 0.42F, 0),
                new Quaternionf().rotateY(-Mth.HALF_PI).rotateX(0.12F), 1.1F, false));
        reno.setBrightnessOverride(new Brightness(4, 6));

        // ---- Desván: el saco del Krampus ----
        poner(l, Piezas.modelo(l, new Vec3(2.9, 76.0, 7.4), "saco_papanoel", new Vector3f(0, 0.55F, 0),
                new Quaternionf().rotateY(0.6F).rotateZ(0.15F), 1.1F, false));

        // ---- El gorro de Papá Noel, abandonado en la mecedora del porche ----
        poner(l, Piezas.modelo(l, new Vec3(-2.5, 66.5, -1.5), "gorro_navidad", new Vector3f(0, 0.2F, 0),
                new Quaternionf().rotateY(0.9F).rotateX(0.5F), 0.55F, false));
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
            }
        }

        // ---- Esfera del reloj de pie del salón ----
        Display.ItemDisplay reloj = Piezas.objeto(l, new Vec3(-5.96, 68.5, 11.5), new ItemStack(Items.CLOCK), new Vector3f(), 0.55F, 90F);
        poner(l, reloj);
        reloj.setBrightnessOverride(new Brightness(6, 6));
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
            Display.ItemDisplay d = poner(l, Piezas.modelo(l, p, "bola_" + (LUCES.size() % 6), new Vector3f(), new Quaternionf(), 0.3F, true));
            LUCES.add(d);
        }
    }

    private static <T extends Entity> T poner(ServerLevel l, T e) {
        Piezas.anadir(l, e);
        TODO.add(e);
        return e;
    }

    /** Parpadeo: de vez en cuando se apagan un par de bombillas un momento. */
    static void tick(int t) {
        if (!encendidas || LUCES.isEmpty() || t % 5 != 0) return;
        RandomSource r = RandomSource.create(t * 31L);
        for (int i = 0; i < LUCES.size() && i < APAGADA_HASTA.length; i++) {
            if (APAGADA_HASTA[i] != 0 && t >= APAGADA_HASTA[i]) {
                APAGADA_HASTA[i] = 0;
                LUCES.get(i).setBrightnessOverride(new Brightness(15, 15));
            }
        }
        if (r.nextFloat() < 0.35F) {
            int i = r.nextInt(Math.min(LUCES.size(), APAGADA_HASTA.length));
            LUCES.get(i).setBrightnessOverride(new Brightness(2, 2));
            APAGADA_HASTA[i] = t + 10 + r.nextInt(40);
        }
    }

    /** Apagón (todas las luces fuera) o vuelta de la luz. */
    static void luces(boolean on) {
        encendidas = on;
        for (int i = 0; i < LUCES.size(); i++) {
            LUCES.get(i).setBrightnessOverride(on ? new Brightness(15, 15) : new Brightness(1, 1));
            if (i < APAGADA_HASTA.length) APAGADA_HASTA[i] = 0;
        }
    }

    static void quitar() {
        TODO.forEach(Piezas::quitar);
        TODO.clear();
        LUCES.clear();
        java.util.Arrays.fill(APAGADA_HASTA, 0);
    }
}
