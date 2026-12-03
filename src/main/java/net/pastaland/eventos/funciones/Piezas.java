package net.pastaland.eventos.funciones;

import com.mojang.math.Transformation;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Interaction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Piezas decorativas temporales (regalos, trineo, árbol, luces): entidades "display" de bloques
 * vanilla que todos los jugadores ven sin paquete de recursos.
 * <p>
 * Llevan la etiqueta {@link #ETIQUETA}: nunca se guardan en el mundo (ver EntityMixin) y, si alguna
 * quedara guardada por un cierre inesperado, se borra al cargarse.
 */
public final class Piezas {

    public static final String ETIQUETA = "pastaland_temporal";
    private static final Set<Entity> VIVAS = Collections.newSetFromMap(new IdentityHashMap<>());

    private Piezas() {
    }

    /** Un bloque decorativo: centrado en {@code pos} + {@code desplazamiento}, con tamaño {@code tam}. */
    public static Display.BlockDisplay bloque(ServerLevel level, Vec3 pos, BlockState bloque, Vector3f desplazamiento,
                                              Vector3f tam, Quaternionf giro, boolean brillante) {
        Display.BlockDisplay d = new Display.BlockDisplay(EntityType.BLOCK_DISPLAY, level);
        d.setBlockState(bloque);
        // El modelo de bloque va de 0 a 1: se centra en el origen antes de girarlo y escalarlo.
        d.setTransformation(new Transformation(new Matrix4f()
                .translate(desplazamiento).rotate(giro).scale(tam).translate(-0.5F, -0.5F, -0.5F)));
        if (brillante) d.setBrightnessOverride(new Brightness(15, 15));
        d.setViewRange(1.5F);
        d.snapTo(pos.x, pos.y, pos.z, 0F, 0F);
        return registrar(d);
    }

    public static Display.BlockDisplay bloque(ServerLevel level, Vec3 pos, BlockState bloque, Vector3f desplazamiento,
                                              float tam, boolean brillante) {
        return bloque(level, pos, bloque, desplazamiento, new Vector3f(tam), new Quaternionf(), brillante);
    }

    /** Un objeto (se ve en 3D, con su modelo de objeto) centrado en {@code pos} + {@code desplazamiento}. */
    public static Display.ItemDisplay objeto(ServerLevel level, Vec3 pos, net.minecraft.world.item.ItemStack objeto,
                                             Vector3f desplazamiento, float tam, float yaw) {
        Display.ItemDisplay d = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        d.setItemStack(objeto);
        d.setTransformation(new Transformation(new Matrix4f().translate(desplazamiento)
                .rotateY(yaw * (float) Math.PI / 180F).scale(tam)));
        d.setViewRange(1.5F);
        d.snapTo(pos.x, pos.y, pos.z, 0F, 0F);
        return registrar(d);
    }

    public static Display.TextDisplay texto(ServerLevel level, Vec3 pos, Component texto) {
        Display.TextDisplay d = new Display.TextDisplay(EntityType.TEXT_DISPLAY, level);
        d.setText(texto);
        d.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        d.setBackgroundColor(0x60000000);
        d.setViewRange(0.6F);
        d.snapTo(pos.x, pos.y, pos.z, 0F, 0F);
        return registrar(d);
    }

    /** Caja invisible que detecta clics de los jugadores. */
    public static Interaction interaccion(ServerLevel level, Vec3 pos, float ancho, float alto) {
        Interaction i = new Interaction(EntityType.INTERACTION, level);
        i.setWidth(ancho);
        i.setHeight(alto);
        i.setResponse(true);
        i.snapTo(pos.x, pos.y, pos.z, 0F, 0F);
        return registrar(i);
    }

    public static <T extends Entity> T registrar(T entidad) {
        entidad.addTag(ETIQUETA);
        VIVAS.add(entidad);
        return entidad;
    }

    public static void anadir(ServerLevel level, Entity entidad) {
        if (!level.addFreshEntity(entidad)) VIVAS.remove(entidad);
    }

    /**
     * Tareas que no se pueden hacer mientras el servidor carga o descarga un chunk (crear o borrar
     * entidades en ese momento modifica la lista que está recorriendo y crashea el servidor).
     * Se ejecutan al final del tick.
     */
    private static final java.util.ArrayDeque<Runnable> DESPUES = new java.util.ArrayDeque<>();

    public static void despues(Runnable tarea) {
        DESPUES.add(tarea);
    }

    public static void ejecutarPendientes() {
        int n = DESPUES.size(); // Lo que se encole ahora espera al tick siguiente.
        for (int i = 0; i < n && !DESPUES.isEmpty(); i++) {
            try {
                DESPUES.poll().run();
            } catch (RuntimeException ex) {
                net.pastaland.eventos.PastaLandEventos.LOGGER.error("Tarea diferida fallida", ex);
            }
        }
    }

    public static void quitar(Entity entidad) {
        VIVAS.remove(entidad);
        entidad.discard();
    }

    public static void alCargarEntidad(Entity entidad) {
        if (!VIVAS.contains(entidad) && entidad.getTags().contains(ETIQUETA)) {
            despues(entidad::discard);
        }
    }
}
