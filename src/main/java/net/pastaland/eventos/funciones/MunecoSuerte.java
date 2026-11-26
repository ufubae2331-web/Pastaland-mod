package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Muñeco de nieve de la suerte: quien construye un gólem de nieve recibe una bendición festiva. */
public final class MunecoSuerte {

    /** Una bendición cada 5 minutos como mucho, para que no se pueda abusar con granjas. */
    private static final long ESPERA = 20L * 60 * 5;
    private static final Map<UUID, Long> ULTIMA = new HashMap<>();

    private MunecoSuerte() {
    }

    public static void alCrearGolem(ServerLevel level, Entity golem) {
        if (!(golem instanceof SnowGolem) || !GestorEvento.activo() || !PastaLandEventos.config().munecoSuerte) return;
        ServerPlayer constructor = level.getNearestPlayer(golem, 8) instanceof ServerPlayer sp ? sp : null;
        if (constructor != null) Estadisticas.sumar(constructor, Estadisticas.MUNECOS, 1);
        for (ServerPlayer j : level.players()) {
            if (j.distanceToSqr(golem) > 8 * 8) continue;
            long ahora = level.getGameTime();
            Long antes = ULTIMA.get(j.getUUID());
            if (antes != null && ahora - antes < ESPERA) continue;
            ULTIMA.put(j.getUUID(), ahora);
            j.addEffect(new MobEffectInstance(MobEffects.SPEED, 20 * 90, 1));
            j.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 20 * 90, 0));
            j.addEffect(new MobEffectInstance(MobEffects.LUCK, 20 * 300, 0));
            level.sendParticles(ParticleTypes.SNOWFLAKE, j.getX(), j.getY() + 1.5, j.getZ(), 60, 0.8, 1.0, 0.8, 0.05);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, golem.getX(), golem.getY() + 1.5, golem.getZ(), 20, 0.4, 0.6, 0.4, 0.0);
            Premios.sonar(j, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 1.2F);
            j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal(
                    "⛄ ¡El muñeco de nieve te trae suerte! Velocidad, salto y suerte por un rato.").withStyle(ChatFormatting.AQUA)));
        }
    }
}
