package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.Horse;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Rudolph Dorado: muy de vez en cuando un potro que nace (o un caballo salvaje) es un reno especial,
 * más rápido y fuerte que los demás, con la nariz que brilla durante el evento.
 */
public final class RudolphDorado {

    public static final String ETIQUETA = "pastaland_rudolph";
    private static final String REVISADO = "pastaland_rudolph_revisado";
    private static final DustParticleOptions NARIZ = new DustParticleOptions(0xFF2020, 0.9F);
    private static final Set<Horse> CARGADOS = Collections.newSetFromMap(new IdentityHashMap<>());

    private RudolphDorado() {
    }

    public static void alCargarEntidad(Entity e) {
        if (!(e instanceof Horse caballo)) return;
        if (caballo.getTags().contains(ETIQUETA)) {
            CARGADOS.add(caballo);
            return;
        }
        if (caballo.getTags().contains(REVISADO) || !GestorEvento.activo() || !PastaLandEventos.config().rudolphDorado) return;
        // Solo potros recién nacidos o caballos salvajes, nunca el caballo domado de alguien.
        if (caballo.isTamed() && !caballo.isBaby()) return;
        caballo.addTag(REVISADO);
        if (caballo.getRandom().nextDouble() < PastaLandEventos.config().rudolphDoradoProbabilidad) convertir(caballo);
    }

    public static void convertir(Horse caballo) {
        caballo.addTag(ETIQUETA);
        caballo.addTag(REVISADO);
        caballo.setCustomName(Component.literal("Rudolph Dorado").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        fijar(caballo.getAttribute(Attributes.MOVEMENT_SPEED), 0.3375);
        fijar(caballo.getAttribute(Attributes.JUMP_STRENGTH), 1.0);
        fijar(caballo.getAttribute(Attributes.MAX_HEALTH), 30.0);
        caballo.setHealth(caballo.getMaxHealth());
        caballo.setPersistenceRequired();
        CARGADOS.add(caballo);
        if (caballo.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, caballo.getX(), caballo.getY() + 1.2, caballo.getZ(), 50, 0.6, 0.8, 0.6, 0.3);
            for (var j : level.players()) {
                if (j.distanceToSqr(caballo) < 48 * 48) {
                    j.sendSystemMessage(net.pastaland.eventos.evento.GestorEvento.prefijo().append(Component.literal(
                            "✨ ¡Ha aparecido un Rudolph Dorado cerca de ti! Es más rápido y fuerte que cualquier reno.").withStyle(ChatFormatting.GOLD)));
                }
            }
        }
    }

    private static void fijar(AttributeInstance a, double valor) {
        if (a != null) a.setBaseValue(valor);
    }

    public static void alDescargarEntidad(Entity e) {
        if (e instanceof Horse h) CARGADOS.remove(h);
    }

    /** Nariz brillante y destellos dorados mientras dura el evento. */
    public static void alTick(MinecraftServer server, int tick) {
        if (CARGADOS.isEmpty() || tick % 4 != 0 || !GestorEvento.activo()) return;
        for (Horse h : java.util.List.copyOf(CARGADOS)) {
            if (h.isRemoved() || !(h.level() instanceof ServerLevel level)) {
                CARGADOS.remove(h);
                continue;
            }
            float yaw = h.getYHeadRot() * Mth.DEG_TO_RAD;
            float esc = h.getAgeScale();
            Vec3 nariz = h.position().add(-Mth.sin(yaw) * 1.3 * esc, 1.75 * esc, Mth.cos(yaw) * 1.3 * esc);
            level.sendParticles(NARIZ, nariz.x, nariz.y, nariz.z, 2, 0.04, 0.04, 0.04, 0.0);
            if (tick % 12 == 0) {
                level.sendParticles(ParticleTypes.WAX_OFF, h.getX(), h.getY() + 1.2 * esc, h.getZ(), 2, 0.5, 0.5, 0.5, 0.0);
            }
        }
    }
}
