package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.ServerScoreboard;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.ScoreHolder;
import net.minecraft.world.scores.criteria.ObjectiveCriteria;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Guerra de bolas de nieve: durante el evento las bolas empujan un poco más a los jugadores, y un OP
 * puede empezar una batalla con marcador en pantalla.
 */
public final class GuerraBolas {

    private static final String OBJETIVO = "pl_bolas";
    private static int ticksRestantes = 0;
    private static final Map<UUID, Integer> IMPACTOS = new HashMap<>();
    private static final Map<String, Long> ULTIMO_PAR = new HashMap<>();
    private static final Map<UUID, String> NOMBRES = new HashMap<>();

    private GuerraBolas() {
    }

    public static boolean enCurso() {
        return ticksRestantes > 0;
    }

    /** Llamado desde el mixin de la bola de nieve al golpear a una entidad. */
    public static void alImpactar(Projectile bola, Entity objetivo) {
        if (!(objetivo instanceof ServerPlayer golpeado) || !(bola.getOwner() instanceof ServerPlayer tirador)
                || golpeado == tirador || !GestorEvento.activo() || !PastaLandEventos.config().guerraBolas) {
            return;
        }
        // Mismo tirador → mismo objetivo: cuenta una vez cada 3 s (si no, se farmea con una cuenta quieta).
        long ahora = tirador.level().getGameTime();
        String par = tirador.getUUID() + ">" + golpeado.getUUID();
        Long antes = ULTIMO_PAR.get(par);
        boolean cuenta = antes == null || ahora - antes >= 60;
        if (cuenta) ULTIMO_PAR.put(par, ahora);
        Vec3 v = bola.getDeltaMovement().normalize();
        golpeado.knockback(0.45, -v.x, -v.z);
        golpeado.hurtMarked = true;
        if (!cuenta) return;
        if (ULTIMO_PAR.size() > 2000) ULTIMO_PAR.clear();
        Estadisticas.sumar(tirador, Estadisticas.IMPACTOS, 1);
        if (!enCurso()) return;
        int n = IMPACTOS.merge(tirador.getUUID(), 1, Integer::sum);
        NOMBRES.put(tirador.getUUID(), tirador.getGameProfile().name());
        Objective obj = tirador.level().getServer().getScoreboard().getObjective(OBJETIVO);
        if (obj != null) {
            tirador.level().getServer().getScoreboard().getOrCreatePlayerScore(ScoreHolder.forNameOnly(tirador.getGameProfile().name()), obj).set(n);
        }
        Premios.sonar(tirador, SoundEvents.ARROW_HIT_PLAYER, 0.4F, 1.6F);
    }

    public static boolean empezar(MinecraftServer server) {
        if (enCurso() || !PastaLandEventos.config().guerraBolas) return false;
        IMPACTOS.clear();
        NOMBRES.clear();
        ServerScoreboard sb = server.getScoreboard();
        Objective viejo = sb.getObjective(OBJETIVO);
        if (viejo != null) sb.removeObjective(viejo);
        Objective obj = sb.addObjective(OBJETIVO, ObjectiveCriteria.DUMMY,
                Component.literal("❄ Guerra de bolas ❄").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                ObjectiveCriteria.RenderType.INTEGER, true, null);
        sb.setDisplayObjective(DisplaySlot.SIDEBAR, obj);
        ticksRestantes = PastaLandEventos.config().guerraBolasMinutos * 1200;
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("❄ ¡Empieza la guerra de bolas de nieve! Dura "
                        + PastaLandEventos.config().guerraBolasMinutos + " minutos. Cada impacto a otro jugador cuenta.")
                        .withStyle(ChatFormatting.AQUA)), false);
        for (ServerPlayer j : server.getPlayerList().getPlayers()) {
            GestorEvento.titulo(j, Component.literal("❄ ¡Guerra de bolas! ❄").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                    Component.literal("Acierta a los demás jugadores").withStyle(ChatFormatting.WHITE));
        }
        return true;
    }

    public static void alTick(MinecraftServer server) {
        if (!enCurso()) return;
        ticksRestantes--;
        if (ticksRestantes == 600) {
            server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                    .append(Component.literal("❄ ¡Quedan 30 segundos de guerra de bolas!").withStyle(ChatFormatting.AQUA)), false);
        }
        if (ticksRestantes == 0) terminar(server);
    }

    public static void terminar(MinecraftServer server) {
        ticksRestantes = 0;
        ServerScoreboard sb = server.getScoreboard();
        Objective obj = sb.getObjective(OBJETIVO);
        if (obj != null) sb.removeObjective(obj);
        List<Map.Entry<UUID, Integer>> orden = new ArrayList<>(IMPACTOS.entrySet());
        orden.sort((a, b) -> b.getValue() - a.getValue());
        if (orden.isEmpty()) {
            server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                    .append(Component.literal("❄ La guerra de bolas terminó sin impactos.").withStyle(ChatFormatting.GRAY)), false);
            return;
        }
        StringBuilder podio = new StringBuilder();
        String[] medallas = {"🥇", "🥈", "🥉"};
        for (int i = 0; i < Math.min(3, orden.size()); i++) {
            podio.append("\n ").append(medallas[i]).append(" ").append(NOMBRES.get(orden.get(i).getKey()))
                    .append(" — ").append(orden.get(i).getValue()).append(" impactos");
        }
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("❄ ¡Fin de la guerra de bolas!").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                .append(Component.literal(podio.toString()).withStyle(ChatFormatting.WHITE)), false);
        UUID ganador = orden.getFirst().getKey();
        DatosEvento.sumar(DatosEvento.get().victoriasBolas, ganador.toString(), 1);
        ServerPlayer g = server.getPlayerList().getPlayer(ganador);
        if (g != null) Estadisticas.sumar(g, Estadisticas.BOLAS_GANADAS, 1);
        // Podio (2, 1 y 1 sacos) y un saco para cada uno que acertó 5 o más: que valga la pena participar.
        for (int i = 0; i < orden.size(); i++) {
            ServerPlayer j = server.getPlayerList().getPlayer(orden.get(i).getKey());
            if (j == null) continue;
            int sacos = i == 0 ? 2 : i < 3 ? 1 : orden.get(i).getValue() >= 5 ? 1 : 0;
            for (int k = 0; k < sacos; k++) {
                Premios.dar(j, Premios.saco(i < 3 ? "Premio de la guerra de bolas" : "Regalo por participar", Premios.contenidoRegalo(j.getRandom())));
            }
        }
    }
}
