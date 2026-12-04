package net.pastaland.mate;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecart;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Rondas de mate: cuando el mate se pasa entre jugadores sentados (en sillas, escaleras con asiento, etc.),
 * se forma una ronda. Cada 5 pases, todos los de la ronda reciben un pequeño efecto. Se guarda la ronda más
 * larga del servidor. La ronda se termina si pasan 3 minutos sin que nadie pase el mate.
 */
public final class Rondas {

    private static final long CORTE_TICKS = 20L * 60 * 3;
    private static final int PREMIO_CADA = 5;

    private static final class Ronda {
        final Set<UUID> gente = new LinkedHashSet<>();
        int pases = 0;
        long ultimo;
        /** Si el último mate pasado iba cebado: en una ronda de verdad se alterna (lleno → vacío → lleno...). */
        Boolean ultimoCebado;
    }

    private static final Map<UUID, Ronda> RONDAS = new HashMap<>();

    private Rondas() {
    }

    /** Sentado en algo que no sea un caballo, un bote o una vagoneta. */
    public static boolean sentado(ServerPlayer j) {
        Entity v = j.getVehicle();
        return v != null && !(v instanceof AbstractHorse) && !(v instanceof AbstractBoat) && !(v instanceof AbstractMinecart);
    }

    public static void alPasar(ServerPlayer de, ServerPlayer a, boolean cebado) {
        if (!sentado(de) || !sentado(a)) return;
        MinecraftServer server = de.level().getServer();
        long ahora = server.getTickCount();
        Ronda r = RONDAS.get(de.getUUID());
        if (r == null) r = RONDAS.get(a.getUUID());
        if (r == null) r = new Ronda();
        Ronda otra = RONDAS.get(a.getUUID());
        if (otra != null && otra != r) {
            r.gente.addAll(otra.gente);
            r.pases += otra.pases;
        }
        r.gente.add(de.getUUID());
        r.gente.add(a.getUUID());
        for (UUID u : r.gente) RONDAS.put(u, r);
        r.ultimo = ahora;
        // Pasarse el mate ida y vuelta sin tomarlo (ni volver a cebarlo) no suma: así no se farmean récord y efectos.
        if (r.ultimoCebado != null && r.ultimoCebado == cebado) {
            Acciones.avisar(a, "🧉 Ese mate no cuenta para la ronda: hay que tomarlo (o cebarlo) antes de pasarlo", ChatFormatting.YELLOW);
            return;
        }
        r.ultimoCebado = cebado;
        r.pases++;

        Datos d = Datos.get();
        d.pases.merge(de.getUUID().toString(), 1, Integer::sum);
        d.nombres.put(de.getUUID().toString(), de.getGameProfile().name());
        d.nombres.put(a.getUUID().toString(), a.getGameProfile().name());
        Datos.marcar();

        Acciones.avisar(a, "🧉 Ronda de mate · pase " + r.pases + " · " + r.gente.size() + " en la ronda", ChatFormatting.GREEN);
        if (r.pases % PREMIO_CADA == 0) premiar(server, r);
        if (r.pases > d.recordPases) {
            boolean nuevo = d.recordPases > 0 && r.pases == d.recordPases + 1;
            d.recordPases = r.pases;
            d.recordGente = nombres(server, r);
            d.recordFecha = LocalDate.now().toString();
            Datos.marcar();
            if (nuevo) {
                server.getPlayerList().broadcastSystemMessage(PastaLandMate.prefijo().append(Component.literal(
                        "🏆 ¡Nueva ronda de mate más larga del servidor! " + String.join(", ", d.recordGente))
                        .withStyle(ChatFormatting.GOLD)), false);
            }
        }
    }

    private static void premiar(MinecraftServer server, Ronda r) {
        for (UUID u : r.gente) {
            ServerPlayer p = server.getPlayerList().getPlayer(u);
            if (p == null || !sentado(p)) continue;
            p.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 20 * 10, 0));
            p.addEffect(new MobEffectInstance(MobEffects.LUCK, 20 * 120, 0));
            ((ServerLevel) p.level()).sendParticles(ParticleTypes.HEART, p.getX(), p.getEyeY() + 0.5, p.getZ(), 2, 0.3, 0.2, 0.3, 0);
            p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.3F);
            p.sendSystemMessage(PastaLandMate.prefijo().append(Component.literal("🧉 ¡" + r.pases
                    + " pases en la ronda! Buena charla: regeneración y suerte para todos.").withStyle(ChatFormatting.GREEN)));
        }
    }

    private static List<String> nombres(MinecraftServer server, Ronda r) {
        List<String> n = new ArrayList<>();
        for (UUID u : r.gente) {
            ServerPlayer p = server.getPlayerList().getPlayer(u);
            n.add(p != null ? p.getGameProfile().name() : Datos.get().nombres.getOrDefault(u.toString(), "?"));
        }
        return n;
    }

    /** Corta las rondas en las que nadie pasó el mate en 3 minutos. */
    public static void alTick(MinecraftServer server) {
        if (server.getTickCount() % 100 != 0) return;
        long ahora = server.getTickCount();
        Set<Ronda> terminadas = new LinkedHashSet<>();
        for (Iterator<Map.Entry<UUID, Ronda>> it = RONDAS.entrySet().iterator(); it.hasNext(); ) {
            Ronda r = it.next().getValue();
            if (ahora - r.ultimo > CORTE_TICKS) {
                terminadas.add(r);
                it.remove();
            }
        }
        for (Ronda r : terminadas) {
            if (r.pases < 3) continue;
            for (UUID u : r.gente) {
                ServerPlayer p = server.getPlayerList().getPlayer(u);
                if (p != null) p.sendSystemMessage(PastaLandMate.prefijo().append(Component.literal(
                        "La ronda de mate terminó: " + r.pases + " pases entre " + r.gente.size() + ". Récord: "
                                + Datos.get().recordPases + " pases.").withStyle(ChatFormatting.GRAY)));
            }
        }
        Datos.guardarSiHaceFalta();
    }

    public static MutableComponent informe(ServerPlayer j) {
        Datos d = Datos.get();
        MutableComponent m = PastaLandMate.prefijo().append(Component.literal("Rondas de mate 🧉").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD));
        Ronda r = j == null ? null : RONDAS.get(j.getUUID());
        m.append(linea("Tu ronda", r == null ? "no estás en ninguna (siéntate y pasa el mate a alguien sentado)"
                : r.pases + " pases · " + String.join(", ", nombres(j.level().getServer(), r))));
        m.append(linea("Ronda más larga", d.recordPases == 0 ? "todavía nadie"
                : d.recordPases + " pases · " + String.join(", ", d.recordGente) + " (" + d.recordFecha + ")"));
        List<Map.Entry<String, Integer>> top = new ArrayList<>(d.pases.entrySet());
        top.sort((x, y) -> y.getValue() - x.getValue());
        for (int i = 0; i < Math.min(5, top.size()); i++) {
            m.append(linea((i + 1) + ". " + d.nombres.getOrDefault(top.get(i).getKey(), "?"), top.get(i).getValue() + " mates pasados"));
        }
        return m;
    }

    private static Component linea(String clave, String texto) {
        return Component.literal("\n » ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(clave + ": ").withStyle(ChatFormatting.GOLD))
                .append(Component.literal(texto).withStyle(ChatFormatting.WHITE));
    }

    public static void olvidar(UUID u) {
        // Se mantiene en la ronda: si vuelve a conectarse antes de los 3 minutos, sigue contando.
    }
}
