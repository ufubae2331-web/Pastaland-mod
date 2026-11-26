package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Amigo invisible: un OP sortea entre los jugadores conectados; a cada uno le toca regalar a otro en
 * secreto. Se entrega con /navidad amigo regalar (objeto en la mano) y todo se abre en la ceremonia del
 * árbol o cuando el OP lo revela. A quien su amigo no le regaló nada, Papá Noel le deja un regalo.
 */
public final class AmigoInvisible {

    public static final int MAX_OBJETOS = 5;

    private AmigoInvisible() {
    }

    public static boolean enCurso() {
        return !DatosEvento.get().amigoAsignado.isEmpty();
    }

    private static String nombre(String uuid) {
        return DatosEvento.get().nombres.getOrDefault(uuid, "?");
    }

    /** Sortea entre los jugadores conectados (mínimo 3). Devuelve un error o null. */
    public static String sortear(MinecraftServer server) {
        List<ServerPlayer> jugadores = new ArrayList<>(server.getPlayerList().getPlayers().stream().filter(p -> !p.isSpectator()).toList());
        if (jugadores.size() < 3) return "Hacen falta al menos 3 jugadores conectados para el amigo invisible.";
        if (enCurso()) return "Ya hay un amigo invisible en marcha. Revélalo o cancélalo antes de sortear otro.";
        Collections.shuffle(jugadores);
        DatosEvento d = DatosEvento.get();
        d.amigoAsignado.clear();
        d.amigoRegalos.clear();
        // Cada uno le regala al siguiente de la lista mezclada: nadie se regala a sí mismo.
        for (int i = 0; i < jugadores.size(); i++) {
            ServerPlayer da = jugadores.get(i);
            ServerPlayer recibe = jugadores.get((i + 1) % jugadores.size());
            d.nombres.put(da.getUUID().toString(), da.getGameProfile().name());
            d.amigoAsignado.put(da.getUUID().toString(), recibe.getUUID().toString());
        }
        DatosEvento.marcar();
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎁 ¡Sorteo del amigo invisible! Cada uno ha recibido en secreto a quién le tiene que regalar.")
                        .withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)), false);
        for (ServerPlayer j : jugadores) {
            String para = nombre(d.amigoAsignado.get(j.getUUID().toString()));
            GestorEvento.titulo(j, Component.literal("🎁 Amigo invisible").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD),
                    Component.literal("Te toca regalarle a " + para).withStyle(ChatFormatting.WHITE));
            j.sendSystemMessage(GestorEvento.prefijo().append(Component.literal("🤫 Te toca regalarle a ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(para).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD))
                    .append(Component.literal(". Ten el regalo en la mano y usa /navidad amigo regalar. ¡Que no se entere!").withStyle(ChatFormatting.WHITE)));
            Premios.sonar(j, SoundEvents.AMETHYST_BLOCK_CHIME, 1F, 1.5F);
        }
        return null;
    }

    /** /navidad amigo: a quién le regalas y qué llevas entregado. Solo lo ve el propio jugador. */
    public static Component info(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        String para = d.amigoAsignado.get(j.getUUID().toString());
        if (para == null) {
            return GestorEvento.prefijo().append(Component.literal(enCurso()
                    ? "🎁 No participas en este amigo invisible (no estabas conectado en el sorteo)."
                    : "🎁 Ahora mismo no hay amigo invisible. Lo sortea un OP.").withStyle(ChatFormatting.GRAY));
        }
        List<String> regalos = d.amigoRegalos.getOrDefault(j.getUUID().toString(), List.of());
        return GestorEvento.prefijo().append(Component.literal("🤫 Le regalas a ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(nombre(para)).withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD))
                .append(Component.literal(regalos.isEmpty()
                        ? ". Aún no entregaste nada: ten el regalo en la mano y usa /navidad amigo regalar."
                        : ". Entregaste " + regalos.size() + "/" + MAX_OBJETOS + " objetos. Se abre en la ceremonia del árbol.")
                        .withStyle(ChatFormatting.WHITE));
    }

    /** /navidad amigo regalar: entrega lo que tiene en la mano. */
    public static Component regalar(ServerPlayer j) {
        DatosEvento d = DatosEvento.get();
        String id = j.getUUID().toString();
        String para = d.amigoAsignado.get(id);
        if (para == null) return info(j);
        ItemStack enMano = j.getMainHandItem();
        if (enMano.isEmpty()) {
            return GestorEvento.prefijo().append(Component.literal("🎁 Ten el regalo en la mano principal.").withStyle(ChatFormatting.YELLOW));
        }
        List<String> regalos = d.amigoRegalos.computeIfAbsent(id, k -> new ArrayList<>());
        if (regalos.size() >= MAX_OBJETOS) {
            return GestorEvento.prefijo().append(Component.literal("🎁 Ya entregaste " + MAX_OBJETOS + " objetos, ¡es suficiente!")
                    .withStyle(ChatFormatting.YELLOW));
        }
        ItemStack regalo = enMano.copy();
        enMano.setCount(0);
        regalos.add(Estadisticas.aJson(j.level().getServer(), regalo));
        DatosEvento.marcar();
        Premios.sonar(j, SoundEvents.BUNDLE_INSERT, 1F, 1F);
        return GestorEvento.prefijo().append(Component.literal("🎁 Envolviste ").withStyle(ChatFormatting.GREEN))
                .append(Calendario.describir(List.of(regalo)).withStyle(ChatFormatting.WHITE))
                .append(Component.literal(" para " + nombre(para) + " (" + regalos.size() + "/" + MAX_OBJETOS + "). Se abre en la ceremonia del árbol.")
                        .withStyle(ChatFormatting.GREEN));
    }

    /** Para el OP: quién entregó ya (sin desvelar las parejas). */
    public static Component estado() {
        DatosEvento d = DatosEvento.get();
        if (!enCurso()) return GestorEvento.prefijo().append(Component.literal("🎁 No hay amigo invisible en marcha.").withStyle(ChatFormatting.GRAY));
        MutableComponent c = GestorEvento.prefijo().append(Component.literal("🎁 Amigo invisible").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        for (String da : d.amigoAsignado.keySet()) {
            int n = d.amigoRegalos.getOrDefault(da, List.of()).size();
            c.append(Component.literal("\n " + (n > 0 ? "✔ " : "✘ ") + nombre(da) + (n > 0 ? " · " + n + " objeto(s)" : " · aún no regaló"))
                    .withStyle(n > 0 ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        return c;
    }

    /** Abre todos los regalos y desvela quién era el amigo invisible de cada uno. */
    public static void revelar(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        if (!enCurso()) return;
        server.getPlayerList().broadcastSystemMessage(GestorEvento.prefijo()
                .append(Component.literal("🎁 ¡Se abren los regalos del amigo invisible!").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD)), false);
        for (Map.Entry<String, String> e : d.amigoAsignado.entrySet()) {
            String da = e.getKey(), recibe = e.getValue();
            List<String> regalos = d.amigoRegalos.getOrDefault(da, List.of());
            List<String> destino = d.pendientes.computeIfAbsent(recibe, k -> new ArrayList<>());
            if (regalos.isEmpty()) {
                destino.add(Estadisticas.aJson(server, Premios.saco("Regalo de Papá Noel (tu amigo invisible se olvidó)",
                        Premios.contenidoRegalo(RandomSource.create()))));
                BuenosMalos.ajustar(UUID.fromString(da), nombre(da), false, 1);
                server.getPlayerList().broadcastSystemMessage(Component.literal(" 🎁 " + nombre(da) + " → " + nombre(recibe)
                        + "  (se olvidó… ¡Papá Noel le cubrió!)").withStyle(ChatFormatting.GRAY), false);
            } else {
                destino.addAll(regalos);
                server.getPlayerList().broadcastSystemMessage(Component.literal(" 🎁 " + nombre(da) + " → " + nombre(recibe))
                        .withStyle(ChatFormatting.LIGHT_PURPLE), false);
            }
        }
        d.amigoAsignado.clear();
        d.amigoRegalos.clear();
        DatosEvento.marcar();
        for (ServerPlayer j : server.getPlayerList().getPlayers()) Arbol.entregarPendientes(j);
    }

    /** Cancela el amigo invisible y devuelve los regalos entregados a quien los dio. */
    public static void cancelar(MinecraftServer server) {
        DatosEvento d = DatosEvento.get();
        for (Map.Entry<String, List<String>> e : d.amigoRegalos.entrySet()) {
            d.pendientes.computeIfAbsent(e.getKey(), k -> new ArrayList<>()).addAll(e.getValue());
        }
        d.amigoAsignado.clear();
        d.amigoRegalos.clear();
        DatosEvento.marcar();
        for (ServerPlayer j : server.getPlayerList().getPlayers()) Arbol.entregarPendientes(j);
    }
}
