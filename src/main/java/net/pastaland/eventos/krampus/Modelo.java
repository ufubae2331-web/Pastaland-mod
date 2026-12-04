package net.pastaland.eventos.krampus;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.math.Transformation;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Brightness;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * El Krampus en 3D: una entidad "item_display" por hueso (cabeza, mandíbula, lengua, brazos, piernas...),
 * cada una con su modelo del paquete de recursos. El servidor calcula la pose de cada hueso y el cliente
 * interpola entre poses, así que se mueve suave aunque solo se actualice cada pocos ticks.
 * <p>
 * Puede ir montado en una entidad (el jefe: así se mueve con ella) o quieto en un sitio (los sustos de la casa).
 * El esqueleto (huesos, pivotes y giros base) lo genera tools/generar_krampus3d.py.
 */
public final class Modelo {

    record Hueso(String nombre, int padre, Vector3f pivote, Vector3f giro, boolean brilla) {
    }

    static final List<Hueso> HUESOS = new ArrayList<>();
    static final Map<String, Integer> INDICE = new HashMap<>();
    private static float escalaModelo = 2.5F;

    static {
        try (InputStream in = Modelo.class.getResourceAsStream("/assets/pastaland_eventos/krampus/esqueleto.json")) {
            JsonObject raiz = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            escalaModelo = raiz.get("escala").getAsFloat();
            for (JsonElement e : raiz.getAsJsonArray("huesos")) {
                JsonObject h = e.getAsJsonObject();
                String nombre = h.get("nombre").getAsString();
                int padre = h.get("padre").isJsonNull() ? -1 : INDICE.get(h.get("padre").getAsString());
                INDICE.put(nombre, HUESOS.size());
                HUESOS.add(new Hueso(nombre, padre, vec(h.getAsJsonArray("pivote")), vec(h.getAsJsonArray("giro")), h.get("brilla").getAsBoolean()));
            }
        } catch (Exception ex) {
            PastaLandEventos.LOGGER.error("No se pudo leer el esqueleto del Krampus", ex);
        }
    }

    private static Vector3f vec(JsonArray a) {
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    public static int hueso(String nombre) {
        return INDICE.getOrDefault(nombre, -1);
    }

    public static int cantidad() {
        return HUESOS.size();
    }

    // ---------------------------------------------------------------------------------------------

    private final Display.ItemDisplay[] partes;
    private final float escala;
    private final Entity anfitrion;
    private Vec3 pos;
    private float yaw;

    private Modelo(Display.ItemDisplay[] partes, float escala, Entity anfitrion, Vec3 pos, float yaw) {
        this.partes = partes;
        this.escala = escala;
        this.anfitrion = anfitrion;
        this.pos = pos;
        this.yaw = yaw;
    }

    private boolean anfitrionPropio;

    /**
     * Modelo que se mueve solo (sin mob): las piezas van montadas en un item_display vacío e invisible. Así al
     * moverlo se envía la posición de una sola entidad en vez de las 14 piezas.
     */
    public static Modelo crearMovil(ServerLevel level, Vec3 pos, float yaw, float escala) {
        Display.ItemDisplay h = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
        h.snapTo(pos.x, pos.y, pos.z, 0F, 0F);
        h.setViewRange(3F);
        Piezas.registrar(h);
        Piezas.anadir(level, h);
        Modelo m = crear(level, pos, yaw, escala, h);
        m.anfitrionPropio = true;
        return m;
    }

    /** Crea el modelo. Si {@code anfitrion} no es null, las piezas van montadas en él y lo siguen. */
    public static Modelo crear(ServerLevel level, Vec3 pos, float yaw, float escala, Entity anfitrion) {
        Display.ItemDisplay[] partes = new Display.ItemDisplay[HUESOS.size()];
        for (int i = 0; i < HUESOS.size(); i++) {
            Hueso h = HUESOS.get(i);
            Display.ItemDisplay d = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, level);
            ItemStack s = new ItemStack(Items.PAPER);
            s.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath("pastaland", "krampus_" + h.nombre()));
            d.setItemStack(s);
            d.setViewRange(3F);
            // Sin tamaño, el cliente deja de dibujar la pieza cuando su origen sale de pantalla.
            d.setWidth(7F * escala);
            d.setHeight(8F * escala);
            d.setBrightnessOverride(h.brilla() ? new Brightness(15, 15) : new Brightness(10, 6));
            d.snapTo(pos.x, pos.y, pos.z, 0F, 0F);
            Piezas.registrar(d);
            Piezas.anadir(level, d);
            if (anfitrion != null) d.startRiding(anfitrion, true, false);
            partes[i] = d;
        }
        Modelo m = new Modelo(partes, escala, anfitrion, pos, yaw);
        m.aplicar(new Pose(), 0);
        return m;
    }

    /**
     * Ojos con contorno brillante (se ven hasta a través de las paredes) o normales. Solo cambia la pieza "ojos".
     */
    public void ojosBrillantes(boolean si, int color) {
        int i = hueso("ojos");
        if (i < 0) return;
        partes[i].setGlowingTag(si);
        partes[i].setGlowColorOverride(si ? color : -1);
    }

    public boolean vivo() {
        if (anfitrionPropio && anfitrion.isRemoved()) return false;
        for (Display.ItemDisplay d : partes) if (d.isRemoved()) return false;
        return true;
    }

    public Entity anfitrion() {
        return anfitrion;
    }

    /** Para modelos sin mob (los de {@link #crearMovil} o sin anfitrión): lo mueve con {@code interp} ticks de transición. */
    public void mover(Vec3 nueva, float nuevoYaw, int interp) {
        pos = nueva;
        yaw = nuevoYaw;
        if (anfitrionPropio && anfitrion instanceof Display h) {
            h.setPosRotInterpolationDuration(interp);
            h.snapTo(nueva.x, nueva.y, nueva.z, 0F, 0F);
            return;
        }
        for (Display.ItemDisplay d : partes) {
            d.setPosRotInterpolationDuration(interp);
            d.snapTo(nueva.x, nueva.y, nueva.z, 0F, 0F);
        }
    }

    public float yaw() {
        return yaw;
    }

    public void ponerYaw(float y) {
        yaw = y;
    }

    /** Pone la pose. {@code interp}: ticks que tarda el cliente en llegar a ella (0 = de golpe). */
    public void aplicar(Pose p, int interp) {
        float giro = anfitrion instanceof net.minecraft.world.entity.LivingEntity le ? le.yBodyRot : yaw;
        Matrix4f raiz = new Matrix4f();
        if (anfitrion != null && partes.length > 0) {
            Vec3 off = anfitrion.getPassengerRidingPosition(partes[0]).subtract(anfitrion.position());
            raiz.translate((float) -off.x, (float) -off.y, (float) -off.z);
        }
        raiz.rotateY(-giro * ((float) Math.PI / 180F))
                .translate(p.raiz)
                .rotateY(p.raizGiro.y * ((float) Math.PI / 180F))
                .rotateX(p.raizGiro.x * ((float) Math.PI / 180F))
                .rotateZ(p.raizGiro.z * ((float) Math.PI / 180F))
                .scale(escala * p.tamano);
        Matrix4f[] mundo = new Matrix4f[HUESOS.size()];
        for (int i = 0; i < HUESOS.size(); i++) {
            Hueso h = HUESOS.get(i);
            Vector3f g = new Vector3f(h.giro()).add(p.giro[i]);
            Vector3f pv = new Vector3f(h.pivote()).add(p.mover[i]);
            Matrix4f m = new Matrix4f(h.padre() < 0 ? raiz : mundo[h.padre()])
                    .translate(pv)
                    .rotateY(g.y * ((float) Math.PI / 180F))
                    .rotateX(g.x * ((float) Math.PI / 180F))
                    .rotateZ(g.z * ((float) Math.PI / 180F));
            mundo[i] = m;
            ultimo[i] = m;
            Display.ItemDisplay d = partes[i];
            float tam = p.oculto[i] ? 0F : escalaModelo;
            // El cliente gira 180° los item_display: se compensa aquí.
            d.setTransformation(new Transformation(new Matrix4f(m).scale(tam).rotateY((float) Math.PI)));
            d.setTransformationInterpolationDuration(interp);
            d.setTransformationInterpolationDelay(0);
        }
    }

    public void quitar() {
        for (Display.ItemDisplay d : partes) Piezas.quitar(d);
        if (anfitrionPropio) Piezas.quitar(anfitrion);
    }

    private final Matrix4f[] ultimo = new Matrix4f[HUESOS.size()];

    /**
     * Dónde está ahora (según la última pose) un punto de un hueso, en coordenadas del mundo.
     * {@code x, y, z} van en las unidades del esqueleto (z positivo = hacia delante en la cabeza).
     */
    public Vec3 punto(String hueso, float x, float y, float z) {
        int i = hueso(hueso);
        if (i < 0 || ultimo[i] == null || partes.length == 0) return partes.length > 0 ? partes[0].position() : pos;
        Vector3f v = ultimo[i].transformPosition(new Vector3f(x, y, z));
        return partes[0].position().add(v.x, v.y, v.z);
    }

    /** Pose: giro extra (grados) y desplazamiento de cada hueso sobre su posición base, más la raíz. */
    public static final class Pose {
        public final Vector3f[] giro = new Vector3f[HUESOS.size()];
        public final Vector3f[] mover = new Vector3f[HUESOS.size()];
        public final boolean[] oculto = new boolean[HUESOS.size()];
        public final Vector3f raiz = new Vector3f();
        public final Vector3f raizGiro = new Vector3f();
        public float tamano = 1F;

        public Pose() {
            for (int i = 0; i < giro.length; i++) {
                giro[i] = new Vector3f();
                mover[i] = new Vector3f();
            }
        }

        public Pose g(String hueso, float x, float y, float z) {
            int i = hueso(hueso);
            if (i >= 0) giro[i].add(x, y, z);
            return this;
        }

        /** Mezcla: this = this*(1-t) + o*t. */
        public Pose mezclar(Pose o, float t) {
            for (int i = 0; i < giro.length; i++) {
                giro[i].lerp(o.giro[i], t);
                mover[i].lerp(o.mover[i], t);
            }
            raiz.lerp(o.raiz, t);
            raizGiro.lerp(o.raizGiro, t);
            tamano += (o.tamano - tamano) * t;
            return this;
        }
    }
}
