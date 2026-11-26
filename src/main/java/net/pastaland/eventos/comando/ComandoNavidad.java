package net.pastaland.eventos.comando;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.config.ConfigEvento;
import net.pastaland.eventos.config.ConfigEvento.Modo;
import net.pastaland.eventos.evento.AnoNuevo;
import net.pastaland.eventos.evento.ClimaInvernal;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.evento.PapaNoel;
import net.pastaland.eventos.evento.PaqueteRecursos;

import java.time.ZonedDateTime;

/**
 * {@code /pastaland navidad <activar|desactivar|auto|estado|recargar|probar-ano-nuevo>}
 * <p>
 * Todo el árbol exige nivel de permiso de OP (gamemaster, nivel 2). Los jugadores sin OP ni siquiera
 * ven el comando en el autocompletado.
 */
public final class ComandoNavidad {

    private ComandoNavidad() {
    }

    public static void registrar(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("pastaland")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("navidad")
                        .executes(ComandoNavidad::estado)
                        .then(Commands.literal("activar").executes(ctx -> cambiarModo(ctx, Modo.ACTIVADO)))
                        .then(Commands.literal("desactivar").executes(ctx -> cambiarModo(ctx, Modo.DESACTIVADO)))
                        .then(Commands.literal("auto").executes(ctx -> cambiarModo(ctx, Modo.AUTO)))
                        .then(Commands.literal("estado").executes(ComandoNavidad::estado))
                        .then(Commands.literal("recargar").executes(ComandoNavidad::recargar))
                        .then(Commands.literal("paquete")
                                .executes(ComandoNavidad::ayudaPaquete)
                                .then(Commands.argument("enlace", StringArgumentType.greedyString())
                                        .executes(ComandoNavidad::ponerPaquete)))
                        .then(Commands.literal("probar-ano-nuevo").executes(ComandoNavidad::probarAnoNuevo))
                        .then(Commands.literal("papanoel")
                                .executes(ctx -> invocarPapaNoel(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.literal("despedir").executes(ComandoNavidad::despedirPapaNoel))
                                .then(Commands.argument("jugador", EntityArgument.player())
                                        .executes(ctx -> invocarPapaNoel(ctx, EntityArgument.getPlayer(ctx, "jugador")))))));
    }

    private static int cambiarModo(CommandContext<CommandSourceStack> ctx, Modo modo) {
        CommandSourceStack fuente = ctx.getSource();
        ConfigEvento config = PastaLandEventos.config();
        config.modo = modo;
        config.guardar();
        GestorEvento.sincronizar(fuente.getServer(), true);

        MutableComponent mensaje = switch (modo) {
            case ACTIVADO -> Component.literal("Evento ACTIVADO manualmente. Seguirá activo hasta que lo desactives o vuelvas a modo auto.");
            case DESACTIVADO -> Component.literal("Evento DESACTIVADO manualmente. No se activará solo hasta que vuelvas a modo auto.");
            case AUTO -> Component.literal("Modo AUTO: el evento se activa solo del " + config.fechaInicio + " al " + config.fechaFin
                    + " (MM-dd). Ahora mismo está " + (GestorEvento.activo() ? "ACTIVO" : "INACTIVO") + ".");
        };
        fuente.sendSuccess(() -> GestorEvento.prefijo().append(mensaje.withStyle(ChatFormatting.GREEN)), true);
        return 1;
    }

    private static int estado(CommandContext<CommandSourceStack> ctx) {
        ConfigEvento config = PastaLandEventos.config();
        boolean activo = GestorEvento.activo();
        ZonedDateTime ahora = config.ahora();
        ctx.getSource().sendSuccess(() -> GestorEvento.prefijo()
                .append(Component.literal("Evento de Navidad y Año Nuevo").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD))
                .append(linea("Estado", activo ? "ACTIVO ❄" : "INACTIVO", activo ? ChatFormatting.GREEN : ChatFormatting.RED))
                .append(linea("Modo", config.modo.name(), ChatFormatting.YELLOW))
                .append(linea("Fechas (auto)", config.fechaInicio + " → " + config.fechaFin, ChatFormatting.WHITE))
                .append(linea("Hora del servidor", ahora.toLocalDate() + " " + ahora.toLocalTime().withNano(0) + " (" + config.zona() + ")", ChatFormatting.WHITE))
                .append(linea("Biomas enfriados", ClimaInvernal.aplicado() ? "sí" : "no", ChatFormatting.WHITE))
                .append(linea("Congelar agua", config.congelarAgua ? "sí" : "no", ChatFormatting.WHITE))
                .append(linea("Papá Noel", !config.papaNoelActivo ? "desactivado"
                        : PapaNoel.cantidad() + " cargado(s), se queda " + config.papaNoelMinutos + " min"
                        + (config.papaNoelVisitaCadaMinutos > 0 ? ", visita cada " + config.papaNoelVisitaCadaMinutos + " min" : ""), ChatFormatting.WHITE))
                .append(lineaPaquete(ctx.getSource().getServer(), activo))
                .append(linea("Año Nuevo", config.celebrarAnoNuevo ? "celebración activada" : "sin celebración", ChatFormatting.WHITE)), false);
        return activo ? 1 : 0;
    }

    private static int ayudaPaquete(CommandContext<CommandSourceStack> ctx) {
        ctx.getSource().sendSuccess(() -> GestorEvento.prefijo().append(Component.literal(
                "Sube config/pastaland-eventos/PastaLand-Navidad.zip (del servidor) a mc-packs.net, copia el «Download URL» y usa:\n"
                        + "/pastaland navidad paquete <enlace>").withStyle(ChatFormatting.YELLOW)), false);
        return 1;
    }

    private static int ponerPaquete(CommandContext<CommandSourceStack> ctx) {
        String enlace = StringArgumentType.getString(ctx, "enlace").trim();
        if (!enlace.startsWith("http://") && !enlace.startsWith("https://")) {
            ctx.getSource().sendFailure(GestorEvento.prefijo().append(Component.literal(
                    "Eso no parece un enlace (tiene que empezar por https://).").withStyle(ChatFormatting.RED)));
            return 0;
        }
        ConfigEvento config = PastaLandEventos.config();
        config.paqueteUrl = enlace;
        config.paqueteSha1 = "";
        config.guardar();
        reenviarPaquete(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> GestorEvento.prefijo().append(Component.literal(
                "Enlace guardado. Comprobando que el .zip es el correcto…").withStyle(ChatFormatting.GREEN)), true);
        return 1;
    }

    /** Comprueba el enlace y vuelve a ofrecer el paquete a quien ya está conectado. */
    private static void reenviarPaquete(net.minecraft.server.MinecraftServer server) {
        PaqueteRecursos.verificar(server);
        if (GestorEvento.activo()) PaqueteRecursos.enviarATodos(server);
    }

    private static int recargar(CommandContext<CommandSourceStack> ctx) {
        PastaLandEventos.recargarConfig();
        GestorEvento.sincronizar(ctx.getSource().getServer(), true);
        reenviarPaquete(ctx.getSource().getServer());
        ctx.getSource().sendSuccess(() -> GestorEvento.prefijo()
                .append(Component.literal("Configuración recargada desde config/pastaland-eventos.json").withStyle(ChatFormatting.GREEN)), true);
        return 1;
    }

    private static int probarAnoNuevo(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack fuente = ctx.getSource();
        AnoNuevo.celebrar(fuente.getServer(), PastaLandEventos.config().ahora().getYear() + 1);
        fuente.sendSuccess(() -> GestorEvento.prefijo()
                .append(Component.literal("Celebración de Año Nuevo lanzada (prueba).").withStyle(ChatFormatting.GREEN)), true);
        return 1;
    }

    private static int invocarPapaNoel(CommandContext<CommandSourceStack> ctx, ServerPlayer jugador) {
        CommandSourceStack fuente = ctx.getSource();
        if (!GestorEvento.activo()) {
            fuente.sendFailure(GestorEvento.prefijo().append(Component.literal(
                    "Papá Noel solo viene durante el evento. Actívalo con /pastaland navidad activar").withStyle(ChatFormatting.RED)));
            return 0;
        }
        if (PapaNoel.invocarCerca(jugador) == null) {
            fuente.sendFailure(GestorEvento.prefijo().append(Component.literal("No se pudo invocar a Papá Noel ahí.").withStyle(ChatFormatting.RED)));
            return 0;
        }
        fuente.sendSuccess(() -> GestorEvento.prefijo().append(Component.literal("🎅 Papá Noel va de camino hacia "
                + jugador.getGameProfile().name() + ".").withStyle(ChatFormatting.GREEN)), true);
        return 1;
    }

    private static int despedirPapaNoel(CommandContext<CommandSourceStack> ctx) {
        int n = PapaNoel.despedirTodos();
        ctx.getSource().sendSuccess(() -> GestorEvento.prefijo().append(Component.literal(
                n == 0 ? "No hay ningún Papá Noel cerca de jugadores." : "Papá Noel se despide (" + n + ").").withStyle(ChatFormatting.GREEN)), true);
        return n;
    }

    private static Component lineaPaquete(net.minecraft.server.MinecraftServer server, boolean activo) {
        if (!PaqueteRecursos.configurado()) {
            return linea("Paquete de recursos", "sin enlace (usa /pastaland navidad paquete <enlace>)", ChatFormatting.YELLOW);
        }
        String v = PaqueteRecursos.verificacion();
        net.minecraft.network.chat.MutableComponent c = Component.empty()
                .append(linea("Paquete de recursos", activo ? "se envía a los jugadores" : "listo, se enviará cuando el evento esté activo",
                        activo ? ChatFormatting.GREEN : ChatFormatting.YELLOW))
                .append(linea("  Enlace guardado", PastaLandEventos.config().paqueteUrl, ChatFormatting.WHITE))
                .append(linea("  Comprobación", v == null ? "sin comprobar" : v,
                        PaqueteRecursos.verificacionOk() ? ChatFormatting.GREEN : ChatFormatting.RED));
        for (var j : server.getPlayerList().getPlayers()) {
            String e = PaqueteRecursos.estadoDe(j.getUUID());
            c.append(linea("  " + j.getGameProfile().name(), e, e.startsWith("cargado") ? ChatFormatting.GREEN : ChatFormatting.RED));
        }
        return c;
    }

    private static Component linea(String clave, String valor, ChatFormatting color) {
        return Component.literal("\n » ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(clave + ": ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(valor).withStyle(color));
    }
}
