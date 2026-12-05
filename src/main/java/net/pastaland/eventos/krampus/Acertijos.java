package net.pastaland.eventos.krampus;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Brightness;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * El acertijo final de la casa cambia cada partida:
 * <ul>
 *   <li><b>Melodía</b>: la cajita de música toca y hay que repetirla con las campanas del árbol (lo de siempre).</li>
 *   <li><b>Código</b>: cuatro ruedas de colores sobre la repisa de la chimenea; cada nota de los niños tiene escrito
 *   el número de su color.</li>
 *   <li><b>Cuadros</b>: cuatro cuadritos con una flecha que gira al tocarlos; cada nota dice hacia dónde mira la
 *   flecha de su color.</li>
 * </ul>
 * La melodía la lleva {@link Pesadilla}; aquí están los otros dos.
 */
final class Acertijos {

    private Acertijos() {
    }

    enum Modo {MELODIA, CODIGO, CUADROS}

    static Modo modo = Modo.MELODIA;
    /** Si un OP eligió el acertijo de la próxima partida. */
    static Modo forzado;
    /** Lo que hay que poner en cada color: dígito (código) o giro 0..3 (cuadros). */
    private static final int[] META = new int[4];
    private static final int[] ACTUAL = new int[4];
    private static final Display[] VISTA = new Display[4];
    private static final Display.TextDisplay[] NUMERO = new Display.TextDisplay[4];
    private static final Interaction[] TOQUE = new Interaction[4];
    private static final List<Entity> PIEZAS = new ArrayList<>();
    private static boolean activo;

    private static final String[] FLECHAS = {"↓", "←", "↑", "→"};
    /** Sobre la repisa de la chimenea, a los lados de la cajita (pared oeste del salón, cara x = -7). */
    private static final double[] Z = {5.25, 5.9, 7.1, 7.75};

    /** Elige el acertijo de esta partida (antes de crear las notas). */
    static void elegir(RandomSource r) {
        modo = forzado != null ? forzado : Modo.values()[r.nextInt(Modo.values().length)];
        forzado = null;
        for (int i = 0; i < 4; i++) {
            if (modo == Modo.CODIGO) {
                META[i] = r.nextInt(10);
                ACTUAL[i] = 0;
                if (META[i] == 0) META[i] = 1 + r.nextInt(9);
            } else {
                META[i] = r.nextInt(4);
                ACTUAL[i] = (META[i] + 1 + r.nextInt(3)) % 4;
            }
        }
    }

    static String describir() {
        if (modo == Modo.MELODIA) return "acertijo: melodía";
        StringBuilder b = new StringBuilder("acertijo: " + modo.name().toLowerCase() + " (actual / solución:");
        for (int i = 0; i < 4; i++) {
            b.append(' ').append(modo == Modo.CODIGO ? String.valueOf(ACTUAL[i]) : FLECHAS[ACTUAL[i]]).append('/')
                    .append(modo == Modo.CODIGO ? String.valueOf(META[i]) : FLECHAS[META[i]]);
        }
        return b.append(")").toString();
    }

    /** Lo que se añade a la nota de la campana {@code i}. */
    static String pista(int i) {
        return switch (modo) {
            case MELODIA -> "";
            case CODIGO -> "\n🔢 Mi número es el " + META[i];
            case CUADROS -> "\n🖼 Mi flecha mira " + FLECHAS[META[i]];
        };
    }

    /** Lo que dice el mensaje cuando las 4 campanas están en el árbol. */
    static Component anuncio() {
        return switch (modo) {
            case MELODIA -> Component.literal("Las 4 campanas cuelgan del árbol… y la cajita de música de la chimenea empieza a girar sola.");
            case CODIGO -> Component.literal("Las 4 campanas cuelgan del árbol… y sobre la chimenea aparecen cuatro ruedas de colores. "
                    + "Las notas de los niños tienen los números.");
            case CUADROS -> Component.literal("Las 4 campanas cuelgan del árbol… y sobre la chimenea cuatro cuadritos con flechas empiezan a temblar. "
                    + "Las notas de los niños dicen hacia dónde miran.");
        };
    }

    /** Pone las ruedas o los cuadros sobre la repisa. */
    static void empezar(ServerLevel l) {
        quitar();
        activo = true;
        for (int i = 0; i < 4; i++) {
            Vec3 p = new Vec3(-6.97, 69.3, Z[i]);
            int color = Pesadilla.COLORES[i];
            if (modo == Modo.CODIGO) {
                // Rueda: disco del color de la campana con el número encima.
                Display.BlockDisplay disco = Piezas.bloque(l, p, lana(i), new Vector3f(0.02F, 0, 0), new Vector3f(0.04F, 0.5F, 0.5F), new Quaternionf(), true);
                Piezas.anadir(l, disco);
                PIEZAS.add(disco);
                Display.TextDisplay t = Piezas.texto(l, p.add(0.06, -0.18, 0), numero(i));
                t.setBillboardConstraints(Display.BillboardConstraints.FIXED);
                t.setBackgroundColor(0);
                t.setTransformation(new Transformation(new Matrix4f().rotateY(-90F * net.minecraft.util.Mth.DEG_TO_RAD).scale(1.3F)));
                t.setViewRange(0.4F);
                Piezas.anadir(l, t);
                NUMERO[i] = t;
                PIEZAS.add(t);
            } else {
                Display.BlockDisplay marco = Piezas.bloque(l, p, lana(i), new Vector3f(0.01F, 0, 0), new Vector3f(0.03F, 0.56F, 0.56F), new Quaternionf(), false);
                Piezas.anadir(l, marco);
                PIEZAS.add(marco);
                Display.ItemDisplay f = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, l);
                f.setItemStack(new ItemStack(Items.ARROW));
                f.setItemTransform(ItemDisplayContext.FIXED);
                f.setBrightnessOverride(new Brightness(15, 15));
                f.setViewRange(0.4F);
                f.snapTo(p.x + 0.05, p.y, p.z, 0, 0);
                f.setTransformation(giroFlecha(ACTUAL[i]));
                Piezas.registrar(f);
                Piezas.anadir(l, f);
                VISTA[i] = f;
                PIEZAS.add(f);
            }
            Interaction in = Piezas.interaccion(l, p.add(0.1, -0.3, 0), 0.6F, 0.6F);
            Piezas.anadir(l, in);
            TOQUE[i] = in;
            PIEZAS.add(in);
            l.sendParticles(new net.minecraft.core.particles.DustParticleOptions(color, 1.2F), p.x + 0.2, p.y, p.z, 10, 0.05, 0.2, 0.2, 0);
        }
        l.playSound(null, BlockPos.containing(Escenarios.CAJITA), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.MASTER, 1.5F, 0.6F);
    }

    private static net.minecraft.world.level.block.state.BlockState lana(int i) {
        return (switch (i) {
            case 0 -> Blocks.RED_CONCRETE;
            case 1 -> Blocks.LIME_CONCRETE;
            case 2 -> Blocks.BLUE_CONCRETE;
            default -> Blocks.YELLOW_CONCRETE;
        }).defaultBlockState();
    }

    private static Component numero(int i) {
        return Component.literal(String.valueOf(ACTUAL[i])).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD);
    }

    /** La flecha girada para que mire abajo/izquierda/arriba/derecha (comprobado en el cliente, ver FLECHAS). */
    private static Transformation giroFlecha(int k) {
        float ang = (float) Math.toRadians(-135 + 90 * k);
        return new Transformation(new Matrix4f().rotateY((float) -Math.PI / 2).rotateZ(ang).scale(0.45F));
    }

    /** True si el clic era de este acertijo. */
    static boolean alInteractuar(ServerPlayer j, Entity e) {
        if (!activo) return false;
        for (int i = 0; i < 4; i++) {
            if (e != TOQUE[i]) continue;
            ServerLevel l = (ServerLevel) j.level();
            if (modo == Modo.CODIGO) {
                ACTUAL[i] = (ACTUAL[i] + 1) % 10;
                NUMERO[i].setText(numero(i));
                l.playSound(null, BlockPos.containing(TOQUE[i].position()), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.MASTER, 0.8F, 0.8F + ACTUAL[i] * 0.08F);
            } else {
                ACTUAL[i] = (ACTUAL[i] + 1) % 4;
                Display.ItemDisplay f = (Display.ItemDisplay) VISTA[i];
                f.setTransformation(giroFlecha(ACTUAL[i]));
                f.setTransformationInterpolationDuration(4);
                f.setTransformationInterpolationDelay(0);
                l.playSound(null, BlockPos.containing(TOQUE[i].position()), SoundEvents.WOODEN_BUTTON_CLICK_ON, SoundSource.MASTER, 1F, 0.7F + ACTUAL[i] * 0.15F);
            }
            if (resuelto()) {
                activo = false;
                Vec3 c = Escenarios.CAJITA;
                l.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, c.x, c.y + 0.5, c.z, 60, 0.3, 0.5, 0.8, 0.3);
                Pesadilla.acertijoResuelto(l);
            }
            return true;
        }
        return false;
    }

    private static boolean resuelto() {
        for (int i = 0; i < 4; i++) if (ACTUAL[i] != META[i]) return false;
        return true;
    }

    static void quitar() {
        PIEZAS.forEach(Piezas::quitar);
        PIEZAS.clear();
        for (int i = 0; i < 4; i++) {
            VISTA[i] = null;
            NUMERO[i] = null;
            TOQUE[i] = null;
        }
        activo = false;
    }
}
