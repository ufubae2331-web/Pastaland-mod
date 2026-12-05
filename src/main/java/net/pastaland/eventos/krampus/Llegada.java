package net.pastaland.eventos.krampus;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetCameraPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.funciones.Piezas;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * La llegada a la esfera, como en una película: la primera vez que alguien entra en una partida, su cámara se va
 * acercando a la casa por el camino nevado mientras las ventanas se encienden una a una; luego vuelve a sus ojos.
 * <p>
 * La cámara es una entidad de exhibición invisible que el cliente usa como punto de vista (paquete vanilla de
 * cámara), así que funciona sin mods ni paquete de recursos. Durante el viaje el jugador no puede moverse.
 */
final class Llegada {

    private Llegada() {
    }

    private static final int DURACION = 170;
    /** Desde lo alto de la bola (por dentro del cristal, radio 32), bajando sobre el bosque hasta la puerta. */
    private static final Vec3[] RECORRIDO = {
            new Vec3(-12, 79, -14), new Vec3(-6, 74, -21), new Vec3(-1.5, 70, -18), new Vec3(0.5, 68.6, -13.5), new Vec3(0.5, 67.6, -8.5)};
    private static final float[][] MIRADA = {{-31F, 24F}, {-13F, 12F}, {-5F, 7F}, {0F, 4F}, {0F, 2F}};
    /** Momento del rayo sobre el pararrayos de la torre. */
    private static final int RAYO = 55;

    private record Viaje(ServerPlayer jugador, Display.ItemDisplay camara, int[] tick) {
    }

    private static final List<Viaje> VIAJES = new ArrayList<>();
    private static final Set<UUID> VISTOS = new HashSet<>();

    /** Empieza la llegada de {@code j} (solo la primera vez que entra en esta partida). */
    static void empezar(ServerPlayer j, ServerLevel l) {
        if (!VISTOS.add(j.getUUID())) return;
        Display.ItemDisplay cam = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, l);
        Vec3 p = RECORRIDO[0];
        cam.snapTo(p.x, p.y, p.z, MIRADA[0][0], MIRADA[0][1]);
        cam.setPosRotInterpolationDuration(2);
        cam.setViewRange(4F);
        Piezas.registrar(cam);
        Piezas.anadir(l, cam);
        VIAJES.add(new Viaje(j, cam, new int[]{0}));
        // El paquete de cámara se manda un par de ticks después: si llega antes que la entidad, el cliente lo ignora.
        j.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, DURACION + 10, 10, false, false));
        j.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, DURACION + 10, 250, false, false));
        AdornosCasa.encenderVentanas(DURACION - 20);
    }

    static void tick() {
        tickFoto();
        VIAJES.removeIf(v -> {
            int k = ++v.tick()[0];
            ServerPlayer j = v.jugador();
            if (k >= DURACION || j.isRemoved() || j.level() != v.camara().level()) {
                terminar(v);
                return true;
            }
            if (k == 3 || k == 10) j.connection.send(new ClientboundSetCameraPacket(v.camara()));
            if (k == RAYO) SustosCasa.rayoTorre((ServerLevel) v.camara().level());
            // Curva suave por los puntos del recorrido.
            float f = (float) k / DURACION;
            float e = f * f * (3 - 2 * f);
            float tramo = e * (RECORRIDO.length - 1);
            int i = Math.min(RECORRIDO.length - 2, (int) tramo);
            float u = tramo - i;
            Vec3 pos = RECORRIDO[i].lerp(RECORRIDO[i + 1], u);
            float yaw = Mth.lerp(u, MIRADA[i][0], MIRADA[i + 1][0]);
            float pitch = Mth.lerp(u, MIRADA[i][1], MIRADA[i + 1][1]);
            Display.ItemDisplay c = v.camara();
            c.setPos(pos.x, pos.y, pos.z);
            c.setYRot(yaw);
            c.setXRot(pitch);
            c.setYHeadRot(yaw);
            return false;
        });
    }

    private static void terminar(Viaje v) {
        if (!v.jugador().isRemoved()) v.jugador().connection.send(new ClientboundSetCameraPacket(v.jugador()));
        Piezas.quitar(v.camara());
    }

    static void quitarTodo() {
        VIAJES.forEach(Llegada::terminar);
        VIAJES.clear();
        VISTOS.clear();
        terminarFoto();
    }

    // ---- Cámara fija de la foto de grupo -------------------------------------------------------------

    private static Display.ItemDisplay camaraFoto;
    private static final List<ServerPlayer> EN_FOTO = new ArrayList<>();
    /** El cliente no dibuja al propio jugador mientras mira por otra entidad: cada uno sale como un maniquí con su skin. */
    private static final List<net.minecraft.world.entity.decoration.Mannequin> MANIQUIES = new ArrayList<>();
    private static int fotoTick, fotoDuracion;
    private static float fotoYaw;

    /** Todos ven por la misma cámara quieta (la "cámara de fotos") durante {@code ticks}. */
    static void foto(ServerLevel l, Vec3 pos, float yaw, float pitch, List<ServerPlayer> jugadores, int ticks) {
        terminarFoto();
        camaraFoto = new Display.ItemDisplay(EntityType.ITEM_DISPLAY, l);
        camaraFoto.snapTo(pos.x, pos.y, pos.z, yaw, pitch);
        camaraFoto.setYHeadRot(yaw);
        camaraFoto.setViewRange(4F);
        Piezas.registrar(camaraFoto);
        Piezas.anadir(l, camaraFoto);
        EN_FOTO.addAll(jugadores);
        fotoTick = 0;
        fotoYaw = yaw + 180F;
        fotoDuracion = ticks;
    }

    static void tickFoto() {
        if (camaraFoto == null) return;
        fotoTick++;
        if (fotoTick == 2) {
            // Los jugadores ya están en su sitio (se los llevó Pesadilla en el mismo tick que se creó la cámara).
            for (ServerPlayer j : EN_FOTO) {
                if (j.isRemoved() || j.level() != camaraFoto.level()) continue;
                var m = new net.minecraft.world.entity.decoration.Mannequin(EntityType.MANNEQUIN, j.level());
                m.setProfile(net.minecraft.world.item.component.ResolvableProfile.createResolved(j.getGameProfile()));
                m.setImmovable(true);
                m.setHideDescription(true);
                m.setInvulnerable(true);
                m.snapTo(j.getX(), j.getY(), j.getZ(), fotoYaw, 0F);
                m.setYHeadRot(fotoYaw);
                m.setYBodyRot(fotoYaw);
                for (var slot : new net.minecraft.world.entity.EquipmentSlot[]{net.minecraft.world.entity.EquipmentSlot.HEAD,
                        net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS,
                        net.minecraft.world.entity.EquipmentSlot.FEET, net.minecraft.world.entity.EquipmentSlot.MAINHAND}) {
                    m.setItemSlot(slot, j.getItemBySlot(slot).copy());
                }
                Piezas.registrar(m);
                Piezas.anadir((ServerLevel) j.level(), m);
                MANIQUIES.add(m);
                j.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, fotoDuracion, 0, false, false));
            }
        }
        if (fotoTick == 3 || fotoTick == 10) {
            for (ServerPlayer j : EN_FOTO) {
                if (!j.isRemoved() && j.level() == camaraFoto.level()) j.connection.send(new ClientboundSetCameraPacket(camaraFoto));
            }
        }
        if (fotoTick >= fotoDuracion) terminarFoto();
    }

    private static void terminarFoto() {
        for (ServerPlayer j : EN_FOTO) {
            if (j.isRemoved()) continue;
            j.connection.send(new ClientboundSetCameraPacket(j));
            j.removeEffect(MobEffects.INVISIBILITY);
        }
        MANIQUIES.forEach(Piezas::quitar);
        MANIQUIES.clear();
        EN_FOTO.clear();
        if (camaraFoto != null) Piezas.quitar(camaraFoto);
        camaraFoto = null;
    }
}
