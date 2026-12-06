package net.pastaland.eventos.cliente;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.red.Paquetes;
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
 * Dibuja los Krampus que manda el servidor ({@link Paquetes.KrampusPose}) con el modelo y la textura del mod
 * (los genera tools/generar_krampus3d.py). El servidor manda una pose cada pocos ticks; acá se pasa de una a otra
 * suave en cada cuadro y se le suma lo que no hace falta sincronizar:
 * <ul>
 *   <li>respiración, balanceo de la cola y la cadena del grillete que cuelga con su propio peso;</li>
 *   <li>destello rojo cuando el mob que lo lleva recibe un golpe;</li>
 *   <li>furia: el pelo se pone rojo brasa, los ojos laten y le sale vapor de los hombros;</li>
 *   <li>vaho por el hocico cuando hace frío (fuera de la guarida).</li>
 * </ul>
 */
public final class KrampusCliente {

    private KrampusCliente() {
    }

    static final Identifier TEXTURA = Identifier.fromNamespaceAndPath(PastaLandEventos.MOD_ID, "textures/entity/krampus.png");

    // ------------------------------------------------------------------------------------------- modelo

    /** Caja ya girada, en el espacio de su hueso: 8 esquinas, normal y UV de cada cara. */
    private record Caja(Vector3f[] esquinas, Vector3f[] normales, float[][] uv, boolean luz, boolean pelo) {
    }

    private record Hueso(String nombre, int padre, Vector3f pivote, Vector3f giro, Caja[] cajas) {
    }

    /** Esquinas de cada cara (índice = x | y<<1 | z<<2), en el orden norte, sur, este, oeste, arriba, abajo. */
    private static final int[][] CARAS = {
            {3, 2, 0, 1}, {6, 7, 5, 4}, {7, 3, 1, 5}, {2, 6, 4, 0}, {2, 3, 7, 6}, {4, 5, 1, 0}};
    private static final float[][] NORMALES = {{0, 0, -1}, {0, 0, 1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};

    private static final List<Hueso> HUESOS = new ArrayList<>();
    private static final Map<String, Integer> INDICE = new HashMap<>();

    static void cargar() {
        try (InputStream in = KrampusCliente.class.getResourceAsStream("/assets/pastaland_eventos/krampus/modelo.json")) {
            JsonObject raiz = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            for (JsonElement e : raiz.getAsJsonArray("huesos")) {
                JsonObject h = e.getAsJsonObject();
                String nombre = h.get("nombre").getAsString();
                int padre = h.get("padre").isJsonNull() ? -1 : INDICE.get(h.get("padre").getAsString());
                List<Caja> cajas = new ArrayList<>();
                for (JsonElement ce : h.getAsJsonArray("cajas")) cajas.add(caja(ce.getAsJsonObject()));
                INDICE.put(nombre, HUESOS.size());
                HUESOS.add(new Hueso(nombre, padre, vec(h.getAsJsonArray("pivote")), vec(h.getAsJsonArray("giro")), cajas.toArray(Caja[]::new)));
            }
            PastaLandEventos.LOGGER.info("[PastaLand] Modelo del Krampus: {} huesos", HUESOS.size());
        } catch (Exception ex) {
            PastaLandEventos.LOGGER.error("[PastaLand] No se pudo leer el modelo del Krampus", ex);
        }
    }

    private static Vector3f vec(JsonArray a) {
        return new Vector3f(a.get(0).getAsFloat(), a.get(1).getAsFloat(), a.get(2).getAsFloat());
    }

    private static Caja caja(JsonObject c) {
        Vector3f a = vec(c.getAsJsonArray("a")), b = vec(c.getAsJsonArray("b"));
        Matrix4f giro = new Matrix4f();
        if (c.has("r")) {
            Vector3f r = vec(c.getAsJsonArray("r")), o = vec(c.getAsJsonArray("o"));
            // Igual que los elementos de los modelos de Minecraft: Rz·Ry·Rx alrededor del origen.
            giro.translate(o).rotateZ(r.z * Mth.DEG_TO_RAD).rotateY(r.y * Mth.DEG_TO_RAD).rotateX(r.x * Mth.DEG_TO_RAD).translate(-o.x, -o.y, -o.z);
        }
        Vector3f[] esq = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            esq[i] = giro.transformPosition(new Vector3f((i & 1) != 0 ? b.x : a.x, (i & 2) != 0 ? b.y : a.y, (i & 4) != 0 ? b.z : a.z));
        }
        Vector3f[] nor = new Vector3f[6];
        for (int f = 0; f < 6; f++) nor[f] = giro.transformDirection(new Vector3f(NORMALES[f][0], NORMALES[f][1], NORMALES[f][2])).normalize();
        JsonArray uvs = c.getAsJsonArray("uv");
        float[][] uv = new float[6][4];
        for (int f = 0; f < 6; f++) {
            JsonArray u = uvs.get(f).getAsJsonArray();
            for (int k = 0; k < 4; k++) uv[f][k] = u.get(k).getAsFloat();
        }
        return new Caja(esq, nor, uv, c.has("luz"), c.has("pelo"));
    }

    static int hueso(String nombre) {
        return INDICE.getOrDefault(nombre, -1);
    }

    // ------------------------------------------------------------------------------------------- estado

    /** Un Krampus en pantalla. */
    private static final class Estado {
        Paquetes.KrampusPose ultimo;
        float[] desde, hasta;
        double inicio;
        int interp;
        // Física de la cadena (ángulo y velocidad en x y z) y de la cola.
        float cadX, cadZ, velX, velZ;
        Vec3 posAnterior;
        float colaLado;
        /** Puntos del mundo calculados en el último cuadro (para las partículas). */
        Vec3 hombroI, hombroD, hocico;
    }

    private static final Map<Integer, Estado> ESTADOS = new HashMap<>();
    private static ClientLevel nivel;

    private static double ahora(float parcial) {
        return EstadoCliente.tick + parcial;
    }

    static void recibir(Paquetes.KrampusPose p) {
        comprobarNivel();
        Estado e = ESTADOS.computeIfAbsent(p.modelo(), k -> new Estado());
        double t = ahora(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        float[] actual = e.hasta == null ? null : interpolar(e, t);
        e.ultimo = p;
        if (actual == null || actual.length != p.datos().length || p.interp() <= 0) {
            e.desde = p.datos().clone();
        } else {
            e.desde = actual;
        }
        e.hasta = p.datos().clone();
        e.inicio = t;
        e.interp = Math.max(1, p.interp());
    }

    static void fin(Paquetes.KrampusFin p) {
        ESTADOS.remove(p.modelo());
    }

    static void limpiar() {
        ESTADOS.clear();
    }

    private static void comprobarNivel() {
        ClientLevel l = Minecraft.getInstance().level;
        if (l != nivel) {
            ESTADOS.clear();
            nivel = l;
        }
    }

    private static float[] interpolar(Estado e, double t) {
        float k = (float) Mth.clamp((t - e.inicio) / e.interp, 0, 1);
        // Suavizado (empieza y termina despacio), como el de los item_display de antes.
        k = k * k * (3 - 2 * k);
        float[] r = new float[e.hasta.length];
        for (int i = 0; i < r.length; i++) r[i] = Mth.lerp(k, e.desde[i], e.hasta[i]);
        return r;
    }

    // ------------------------------------------------------------------------------------------- tick

    /** Física secundaria y partículas (20 veces por segundo). */
    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        comprobarNivel();
        if (mc.level == null || mc.isPaused()) return;
        long t = EstadoCliente.tick;
        for (Estado e : ESTADOS.values()) {
            Paquetes.KrampusPose p = e.ultimo;
            if (p == null) continue;
            // Cadena: péndulo amortiguado que tiende a colgar recto aunque el brazo se mueva.
            float[] d = interpolar(e, t);
            float brazoX = giroAcumulado(d, "cadena", 0), brazoZ = giroAcumulado(d, "cadena", 2);
            Vec3 pos = posicion(p, 1F);
            Vec3 vel = pos == null || e.posAnterior == null ? Vec3.ZERO : pos.subtract(e.posAnterior);
            e.posAnterior = pos;
            e.velX += (-brazoX - e.cadX) * 0.12F - (float) vel.length() * 6F;
            e.velZ += (-brazoZ - e.cadZ) * 0.12F;
            e.velX *= 0.86F;
            e.velZ *= 0.86F;
            e.cadX += e.velX;
            e.cadZ += e.velZ;
            // Cola: se va para el lado contrario al giro y vuelve.
            e.colaLado = e.colaLado * 0.9F + (float) (vel.x * 40);

            if (mc.level.random.nextInt(4) == 0 && p.furia() && e.hombroI != null) {
                mc.level.addParticle(ParticleTypes.LARGE_SMOKE, e.hombroI.x, e.hombroI.y, e.hombroI.z, 0, 0.06, 0);
                mc.level.addParticle(ParticleTypes.LARGE_SMOKE, e.hombroD.x, e.hombroD.y, e.hombroD.z, 0, 0.06, 0);
            }
            if (e.hocico != null && t % 30 < 6 && t % 2 == 0 && EstadoCliente.efecto("guarida") <= 0) {
                mc.level.addParticle(ParticleTypes.WHITE_SMOKE, e.hocico.x, e.hocico.y, e.hocico.z, 0, -0.01, 0);
            }
        }
    }

    /** Suma de giros (eje 0=x, 2=z) de los padres de un hueso más la raíz: lo que hay que compensar para colgar recto. */
    private static float giroAcumulado(float[] d, String nombre, int eje) {
        int i = hueso(nombre);
        if (i < 0 || d.length < HUESOS.size() * 6 + 7) return 0;
        float s = d[HUESOS.size() * 6 + 3 + eje];
        for (int h = HUESOS.get(i).padre(); h >= 0; h = HUESOS.get(h).padre()) {
            s += d[h * 6 + eje] + (eje == 0 ? HUESOS.get(h).giro().x : HUESOS.get(h).giro().z);
        }
        return s;
    }

    private static Vec3 posicion(Paquetes.KrampusPose p, float parcial) {
        if (p.entidad() < 0) return new Vec3(p.x(), p.y(), p.z());
        Entity e = Minecraft.getInstance().level.getEntity(p.entidad());
        return e == null ? null : e.getPosition(parcial);
    }

    // ------------------------------------------------------------------------------------------- dibujo

    static void dibujar(WorldRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || ESTADOS.isEmpty() || HUESOS.isEmpty()) return;
        comprobarNivel();
        float parcial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double t = ahora(parcial);
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.matrices();
        for (Estado e : ESTADOS.values()) {
            Paquetes.KrampusPose p = e.ultimo;
            if (p == null) continue;
            Entity host = p.entidad() < 0 ? null : mc.level.getEntity(p.entidad());
            if (p.entidad() >= 0 && host == null) continue;
            Vec3 pos = host != null ? host.getPosition(parcial) : new Vec3(p.x(), p.y(), p.z());
            if (pos.distanceToSqr(cam) > 200 * 200) continue;
            float yaw = Float.isNaN(p.yaw()) && host instanceof LivingEntity le ? Mth.rotLerp(parcial, le.yBodyRotO, le.yBodyRot) : p.yaw();
            if (Float.isNaN(yaw)) yaw = 0;
            float[] d = interpolar(e, t);
            Matrix4f[] m = huesos(e, p, d, yaw, t);
            if (m == null) continue;
            int luz = LevelRenderer.getLightColor(mc.level, BlockPos.containing(pos.x, pos.y + 2 * p.escala(), pos.z));
            boolean golpe = host instanceof LivingEntity le && le.hurtTime > 0;
            int overlay = golpe ? OverlayTexture.pack(0F, true) : OverlayTexture.NO_OVERLAY;
            // Puntos para las partículas.
            e.hombroI = mundo(pos, m, "brazo_i", 0, 0.3F, -0.2F);
            e.hombroD = mundo(pos, m, "brazo_d", 0, 0.3F, -0.2F);
            e.hocico = mundo(pos, m, "cabeza", 0, 0.3F, 1.15F);

            float pulso = 0.5F + 0.5F * Mth.sin((float) t * 0.35F);
            int pelo = p.furia() ? color(1F, 0.45F + 0.15F * pulso, 0.38F + 0.1F * pulso) : 0xFFFFFFFF;
            int ojos = ojos(p, pulso);
            int oculto = p.oculto();
            ps.pushPose();
            ps.translate(pos.x - cam.x, pos.y - cam.y, pos.z - cam.z);
            ctx.commandQueue().submitCustomGeometry(ps, RenderTypes.entityCutoutNoCull(TEXTURA),
                    (pose, vc) -> emitir(pose, vc, m, oculto, false, luz, overlay, pelo, 0xFFFFFFFF));
            ctx.commandQueue().submitCustomGeometry(ps, RenderTypes.eyes(TEXTURA),
                    (pose, vc) -> emitir(pose, vc, m, oculto, true, 0xF000F0, OverlayTexture.NO_OVERLAY, 0xFFFFFFFF, ojos));
            ps.popPose();
        }
    }

    private static int ojos(Paquetes.KrampusPose p, float pulso) {
        if (p.furia()) return color(1F, 0.55F + 0.45F * pulso, 0.3F + 0.4F * pulso);
        if (p.ojos() != 0) {
            int c = p.ojos();
            return 0xFF000000 | (c & 0xFFFFFF);
        }
        return 0xFFFFFFFF;
    }

    private static int color(float r, float g, float b) {
        return 0xFF000000 | ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
    }

    private static Vec3 mundo(Vec3 base, Matrix4f[] m, String hueso, float x, float y, float z) {
        int i = hueso(hueso);
        if (i < 0) return null;
        Vector3f v = m[i].transformPosition(new Vector3f(x, y, z));
        return base.add(v.x, v.y, v.z);
    }

    /** Matrices de cada hueso (relativas a los pies del Krampus), con la física y la respiración encima. */
    private static Matrix4f[] huesos(Estado e, Paquetes.KrampusPose p, float[] d, float yaw, double t) {
        int n = HUESOS.size();
        if (d.length < n * 6 + 7) return null;
        int k = n * 6;
        Matrix4f raiz = new Matrix4f()
                .rotateY(-yaw * Mth.DEG_TO_RAD)
                .translate(d[k], d[k + 1], d[k + 2])
                .rotateY(d[k + 4] * Mth.DEG_TO_RAD)
                .rotateX(d[k + 3] * Mth.DEG_TO_RAD)
                .rotateZ(d[k + 5] * Mth.DEG_TO_RAD)
                .scale(p.escala() * d[k + 6]);
        Matrix4f[] m = new Matrix4f[n];
        float resp = Mth.sin((float) t * 0.09F);
        for (int i = 0; i < n; i++) {
            Hueso h = HUESOS.get(i);
            float gx = h.giro().x + d[i * 6], gy = h.giro().y + d[i * 6 + 1], gz = h.giro().z + d[i * 6 + 2];
            switch (h.nombre()) {
                case "torso" -> gx += resp * 1.6F;
                case "cabeza" -> gx -= resp * 1.2F;
                case "cola" -> {
                    gy += Mth.sin((float) t * 0.13F) * 16F + e.colaLado;
                    gx += Mth.sin((float) t * 0.07F + 1F) * 7F;
                }
                case "cadena" -> {
                    gx += e.cadX + Mth.sin((float) t * 0.21F) * 3F;
                    gz += e.cadZ;
                }
                default -> {
                }
            }
            m[i] = new Matrix4f(h.padre() < 0 ? raiz : m[h.padre()])
                    .translate(h.pivote().x + d[i * 6 + 3], h.pivote().y + d[i * 6 + 4], h.pivote().z + d[i * 6 + 5])
                    .rotateY(gy * Mth.DEG_TO_RAD)
                    .rotateX(gx * Mth.DEG_TO_RAD)
                    .rotateZ(gz * Mth.DEG_TO_RAD);
        }
        return m;
    }

    private static void emitir(PoseStack.Pose pose, VertexConsumer vc, Matrix4f[] m, int oculto, boolean brillo,
                               int luz, int overlay, int pelo, int ojos) {
        Vector3f v = new Vector3f(), nn = new Vector3f();
        Vector3f[] esq = new Vector3f[8];
        for (int i = 0; i < 8; i++) esq[i] = new Vector3f();
        for (int h = 0; h < HUESOS.size(); h++) {
            if ((oculto & (1 << h)) != 0) continue;
            Matrix4f mh = m[h];
            for (Caja c : HUESOS.get(h).cajas()) {
                if (c.luz() != brillo) continue;
                int col = brillo ? ojos : c.pelo() ? pelo : 0xFFFFFFFF;
                for (int i = 0; i < 8; i++) mh.transformPosition(c.esquinas()[i], esq[i]);
                for (int f = 0; f < 6; f++) {
                    mh.transformDirection(c.normales()[f], nn).normalize();
                    float[] uv = c.uv()[f];
                    int[] cara = CARAS[f];
                    for (int q = 0; q < 4; q++) {
                        v.set(esq[cara[q]]);
                        float u = q == 0 || q == 3 ? uv[0] : uv[2];
                        float w = q < 2 ? uv[1] : uv[3];
                        vc.addVertex(pose, v.x, v.y, v.z).setColor(col).setUv(u, w).setOverlay(overlay).setLight(luz).setNormal(pose, nn.x, nn.y, nn.z);
                    }
                }
            }
        }
    }
}
