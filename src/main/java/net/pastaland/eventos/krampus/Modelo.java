package net.pastaland.eventos.krampus;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.pastaland.eventos.red.Paquetes;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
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
 * El Krampus en 3D. El servidor calcula la pose de cada hueso (cabeza, mandíbula, lengua, brazos, patas, cola,
 * cadena...) y se la manda al mod del cliente ({@link Paquetes.KrampusPose}), que dibuja el modelo con su textura
 * propia y pasa suave de una pose a la siguiente a los cuadros por segundo del jugador. Encima le suma lo que no
 * hace falta sincronizar: el balanceo de la cola y la cadena, la respiración y el destello al recibir un golpe.
 * Las cuentas de dónde golpea ({@link #punto}) siguen siendo del servidor.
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

    /** Modelos vivos, para mandárselos a quien entra o cambia de mundo. */
    private static final Map<Integer, Modelo> VIVOS = new HashMap<>();
    private static int siguienteId = 1;
    /** Hasta dónde se manda la pose (bloques). */
    private static final double ALCANCE = 192;

    private final int id = siguienteId++;
    private final ServerLevel level;
    private final float escala;
    private final Entity anfitrion;
    private Vec3 pos;
    private float yaw;
    private boolean anfitrionPropio, quitado, furia;
    private int ojos;
    private Paquetes.KrampusPose ultimoPaquete;

    private Modelo(ServerLevel level, float escala, Entity anfitrion, Vec3 pos, float yaw) {
        this.level = level;
        this.escala = escala;
        this.anfitrion = anfitrion;
        this.pos = pos;
        this.yaw = yaw;
    }

    static {
        Paquetes.alEntrar(Modelo::mandarTodos);
    }

    /** Le manda a {@code j} todos los modelos de su mundo (al entrar o al cambiar de dimensión). */
    public static void mandarTodos(ServerPlayer j) {
        for (Modelo m : VIVOS.values()) if (m.level == j.level() && m.ultimoPaquete != null) Paquetes.enviar(j, m.ultimoPaquete);
    }

    /**
     * Modelo que se mueve solo (sin mob): va "pegado" a un item_display vacío e invisible, que es lo único que se
     * mueve (el cliente lo interpola y dibuja el Krampus encima).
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

    /**
     * Crea el modelo. Si {@code anfitrion} no es null, el cliente lo dibuja donde esté esa entidad (y con su giro si es
     * un mob); si no, quieto en {@code pos}. El dibujo lo hace el mod del cliente con el modelo y la textura propios.
     */
    public static Modelo crear(ServerLevel level, Vec3 pos, float yaw, float escala, Entity anfitrion) {
        Modelo m = new Modelo(level, escala, anfitrion, pos, yaw);
        VIVOS.put(m.id, m);
        m.aplicar(new Pose(), 0);
        return m;
    }

    /** Ojos con brillo fuerte del color dado, o normales. */
    public void ojosBrillantes(boolean si, int color) {
        int nuevo = si ? (color & 0xFFFFFF) | 0x1000000 : 0;
        if (nuevo == ojos) return;
        ojos = nuevo;
        reenviar();
    }

    /** Pelo enrojecido, ojos más vivos y vapor: la furia del final de la pelea. */
    public void furia(boolean si) {
        if (si == furia) return;
        furia = si;
        reenviar();
    }

    private void reenviar() {
        if (ultimoPaquete == null) return;
        Paquetes.KrampusPose p = ultimoPaquete;
        ultimoPaquete = new Paquetes.KrampusPose(p.modelo(), p.entidad(), p.x(), p.y(), p.z(), p.yaw(), p.escala(), 2, ojos, furia, p.oculto(), p.datos());
        mandar(ultimoPaquete);
    }

    private void mandar(net.minecraft.network.protocol.common.custom.CustomPacketPayload paquete) {
        Vec3 c = anfitrion != null ? anfitrion.position() : pos;
        for (ServerPlayer j : level.players()) if (j.position().distanceToSqr(c) < ALCANCE * ALCANCE) Paquetes.enviar(j, paquete);
    }

    public boolean vivo() {
        if (quitado) return false;
        return !(anfitrionPropio && anfitrion.isRemoved());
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
        Matrix4f raiz = new Matrix4f()
                .rotateY(-giro * ((float) Math.PI / 180F))
                .translate(p.raiz)
                .rotateY(p.raizGiro.y * ((float) Math.PI / 180F))
                .rotateX(p.raizGiro.x * ((float) Math.PI / 180F))
                .rotateZ(p.raizGiro.z * ((float) Math.PI / 180F))
                .scale(escala * p.tamano);
        int n = HUESOS.size();
        float[] datos = new float[n * 6 + 7];
        int oculto = 0;
        for (int i = 0; i < n; i++) {
            Hueso h = HUESOS.get(i);
            Vector3f g = new Vector3f(h.giro()).add(p.giro[i]);
            Vector3f pv = new Vector3f(h.pivote()).add(p.mover[i]);
            ultimo[i] = new Matrix4f(h.padre() < 0 ? raiz : ultimo[h.padre()])
                    .translate(pv)
                    .rotateY(g.y * ((float) Math.PI / 180F))
                    .rotateX(g.x * ((float) Math.PI / 180F))
                    .rotateZ(g.z * ((float) Math.PI / 180F));
            datos[i * 6] = p.giro[i].x;
            datos[i * 6 + 1] = p.giro[i].y;
            datos[i * 6 + 2] = p.giro[i].z;
            datos[i * 6 + 3] = p.mover[i].x;
            datos[i * 6 + 4] = p.mover[i].y;
            datos[i * 6 + 5] = p.mover[i].z;
            if (p.oculto[i]) oculto |= 1 << i;
        }
        int k = n * 6;
        datos[k] = p.raiz.x;
        datos[k + 1] = p.raiz.y;
        datos[k + 2] = p.raiz.z;
        datos[k + 3] = p.raizGiro.x;
        datos[k + 4] = p.raizGiro.y;
        datos[k + 5] = p.raizGiro.z;
        datos[k + 6] = p.tamano;
        ultimoPaquete = new Paquetes.KrampusPose(id, anfitrion == null ? -1 : anfitrion.getId(), pos.x, pos.y, pos.z,
                anfitrion instanceof net.minecraft.world.entity.LivingEntity ? Float.NaN : yaw, escala, interp, ojos, furia, oculto, datos);
        mandar(ultimoPaquete);
    }

    public void quitar() {
        if (quitado) return;
        quitado = true;
        VIVOS.remove(id);
        Paquetes.enviar(level, new Paquetes.KrampusFin(id));
        if (anfitrionPropio) Piezas.quitar(anfitrion);
    }

    private final Matrix4f[] ultimo = new Matrix4f[HUESOS.size()];

    /**
     * Dónde está ahora (según la última pose) un punto de un hueso, en coordenadas del mundo.
     * {@code x, y, z} van en las unidades del esqueleto (z positivo = hacia delante en la cabeza).
     */
    public Vec3 punto(String hueso, float x, float y, float z) {
        Vec3 base = anfitrion != null ? anfitrion.position() : pos;
        int i = hueso(hueso);
        if (i < 0 || ultimo[i] == null) return base;
        Vector3f v = ultimo[i].transformPosition(new Vector3f(x, y, z));
        return base.add(v.x, v.y, v.z);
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
