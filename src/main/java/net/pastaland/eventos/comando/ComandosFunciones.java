package net.pastaland.eventos.comando;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.minecraft.commands.arguments.GameProfileArgument;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.equine.Horse;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import net.pastaland.eventos.funciones.Arbol;
import net.pastaland.eventos.funciones.BuenosMalos;
import net.pastaland.eventos.funciones.Calendario;
import net.pastaland.eventos.funciones.Carreras;
import net.pastaland.eventos.funciones.GuerraBolas;
import net.pastaland.eventos.funciones.Krampus;
import net.pastaland.eventos.funciones.Regalos;
import net.pastaland.eventos.funciones.RudolphDorado;
import net.pastaland.eventos.funciones.Trineo;
import net.pastaland.eventos.panel.PanelOp;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Comandos de las funciones del evento.
 * <ul>
 *   <li>OP: {@code /pastaland panel|carrera|arbol|bolas|krampus|trineo|lista|rudolph}</li>
 *   <li>Todos: {@code /calendario} y {@code /navidad}</li>
 * </ul>
 */
public final class ComandosFunciones {

    private ComandosFunciones() {
    }

    public static void registrar(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("pastaland")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("panel").executes(ctx -> {
                    PanelOp.abrir(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("carrera")
                        .then(Commands.literal("salida").executes(ctx -> marcarCarrera(ctx, true)))
                        .then(Commands.literal("meta").executes(ctx -> marcarCarrera(ctx, false)))
                        .then(Commands.literal("empezar").executes(ctx -> {
                            String error = Carreras.preparar(ctx.getSource().getServer());
                            if (error != null) return fallo(ctx, error);
                            return 1;
                        })))
                .then(Commands.literal("arbol")
                        .then(Commands.literal("aqui").executes(ctx -> {
                            String error = Arbol.colocar(ctx.getSource().getPlayerOrException());
                            if (error != null) return fallo(ctx, error);
                            return ok(ctx, "🎄 Árbol comunitario elegido. Los jugadores donan con clic derecho en el tronco"
                                    + " (los adornos aparecen mientras el evento esté activo).");
                        }))
                        .then(Commands.literal("quitar").executes(ctx -> {
                            Arbol.borrar();
                            return ok(ctx, "🎄 Árbol comunitario quitado (las donaciones se conservan).");
                        }))
                        .then(Commands.literal("ceremonia").executes(ComandosFunciones::ceremonia))
                        .then(Commands.literal("repartir").executes(ComandosFunciones::ceremonia))
                        .then(Commands.literal("gestionar").executes(ctx -> {
                            Arbol.gestionar(ctx.getSource().getPlayerOrException(), 0);
                            return 1;
                        }))
                        .then(Commands.literal("donaciones").executes(ctx -> {
                            Arbol.verDonaciones(ctx.getSource().getPlayerOrException());
                            return 1;
                        })))
                .then(Commands.literal("bolas")
                        .then(Commands.literal("empezar").executes(ctx -> GuerraBolas.empezar(ctx.getSource().getServer())
                                ? 1 : fallo(ctx, "Ya hay una guerra en curso o está desactivada en el panel.")))
                        .then(Commands.literal("terminar").executes(ctx -> {
                            GuerraBolas.terminar(ctx.getSource().getServer());
                            return 1;
                        })))
                .then(Commands.literal("krampus").executes(ctx -> {
                    var s = ctx.getSource().getServer();
                    s.overworld().setDayTime(s.overworld().getDayTime() / 24000 * 24000 + 13000);
                    Krampus.empezar(s);
                    return 1;
                }))
                .then(Commands.literal("trineo").executes(ctx -> Trineo.lanzar(ctx.getSource().getServer())
                        ? 1 : fallo(ctx, "El trineo ya está volando o no hay jugadores en el Overworld.")))
                .then(Commands.literal("regalo").executes(ctx -> {
                    ServerPlayer j = ctx.getSource().getPlayerOrException();
                    var dir = j.getLookAngle().multiply(1, 0, 1).normalize().scale(2.5);
                    var p = j.position().add(dir);
                    var level = (net.minecraft.server.level.ServerLevel) j.level();
                    var suelo = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                            BlockPos.containing(p));
                    Regalos.crear(level, new net.minecraft.world.phys.Vec3(p.x, Math.min(suelo.getY(), j.getY() + 1), p.z),
                            j.getY() + 4, 20 * 60 * 30, "op");
                    return ok(ctx, "🎁 Regalo soltado delante de ti.");
                }))
                .then(Commands.literal("lista").executes(ctx -> {
                    ctx.getSource().sendSuccess(BuenosMalos::lista, false);
                    return 1;
                })
                        .then(Commands.literal("buena").then(puntos(true, 1)))
                        .then(Commands.literal("mala").then(puntos(false, 1)))
                        .then(Commands.literal("quitar-buena").then(puntos(true, -1)))
                        .then(Commands.literal("quitar-mala").then(puntos(false, -1)))
                        .then(Commands.literal("reiniciar").then(Commands.argument("jugadores", GameProfileArgument.gameProfile())
                                .executes(ctx -> {
                                    for (var p : GameProfileArgument.getGameProfiles(ctx, "jugadores")) BuenosMalos.reiniciar(p.id());
                                    return ok(ctx, "📜 Puntos reiniciados.");
                                }))))
                .then(Commands.literal("rudolph").executes(ctx -> {
                    ServerPlayer j = ctx.getSource().getPlayerOrException();
                    Horse h = j.getVehicle() instanceof Horse montado ? montado
                            : j.level().getNearestEntity(Horse.class, net.minecraft.world.entity.ai.targeting.TargetingConditions.forNonCombat(),
                            j, j.getX(), j.getY(), j.getZ(), j.getBoundingBox().inflate(8));
                    if (h == null) return fallo(ctx, "No hay ningún caballo cerca.");
                    RudolphDorado.convertir(h);
                    return ok(ctx, "✨ Ese reno ahora es un Rudolph Dorado.");
                })));

        d.register(Commands.literal("calendario").executes(ctx ->
                Calendario.abrirVentana(ctx.getSource().getPlayerOrException()) ? 1 : 0));

        d.register(Commands.literal("navidad").executes(ComandosFunciones::miNavidad)
                .then(Commands.literal("ranking").executes(ComandosFunciones::ranking))
                .then(Commands.literal("ayuda").executes(ComandosFunciones::ayuda))
                .then(Commands.literal("calendario").executes(ctx ->
                        Calendario.abrirVentana(ctx.getSource().getPlayerOrException()) ? 1 : 0)));
    }

    /** /pastaland lista buena|mala <jugadores> [puntos] */
    private static com.mojang.brigadier.builder.RequiredArgumentBuilder<CommandSourceStack, ?> puntos(boolean buena, int signo) {
        return Commands.argument("jugadores", GameProfileArgument.gameProfile())
                .executes(ctx -> darPuntos(ctx, buena, signo))
                .then(Commands.argument("puntos", IntegerArgumentType.integer(1, 1000))
                        .executes(ctx -> darPuntos(ctx, buena, signo * IntegerArgumentType.getInteger(ctx, "puntos"))));
    }

    private static int darPuntos(CommandContext<CommandSourceStack> ctx, boolean buena, int puntos) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        int n = 0;
        for (var p : GameProfileArgument.getGameProfiles(ctx, "jugadores")) {
            String r = BuenosMalos.ajustar(p.id(), p.name(), buena, puntos);
            ctx.getSource().sendSuccess(() -> GestorEvento.prefijo().append(Component.literal("📜 " + r).withStyle(ChatFormatting.GREEN)), true);
            n++;
        }
        return n;
    }

    private static int ceremonia(CommandContext<CommandSourceStack> ctx) {
        String error = Arbol.empezarCeremonia(ctx.getSource().getServer());
        if (error != null) return fallo(ctx, error);
        return ok(ctx, "🎄 Ceremonia del árbol en marcha. El reparto automático de Nochebuena ya no se hará este año.");
    }

    private static int marcarCarrera(CommandContext<CommandSourceStack> ctx, boolean salida) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer j = ctx.getSource().getPlayerOrException();
        BlockPos p = j.blockPosition();
        DatosEvento.Posicion pos = new DatosEvento.Posicion(j.level().dimension().identifier().toString(), p.getX(), p.getY(), p.getZ());
        if (salida) DatosEvento.get().salidaCarrera = pos;
        else DatosEvento.get().metaCarrera = pos;
        DatosEvento.marcar();
        return ok(ctx, "🦌 " + (salida ? "Salida" : "Meta") + " de la carrera marcada en " + p.getX() + ", " + p.getY() + ", " + p.getZ());
    }

    private static int miNavidad(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer j = ctx.getSource().getPlayerOrException();
        DatosEvento datos = DatosEvento.get();
        String id = j.getUUID().toString();
        BuenosMalos.Estado e = BuenosMalos.estado(j.getUUID());
        int dia = Calendario.diaDeHoy();
        MutableComponent m = GestorEvento.prefijo().append(Component.literal("Tu Navidad").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(linea("Lista de Papá Noel", switch (e) {
                    case BUENO -> "😇 buenos";
                    case MALO -> "😈 malos";
                    case NORMAL -> "ninguna (¡pórtate bien!)";
                }))
                .append(linea("Regalos encontrados", String.valueOf(datos.regalosEncontrados.getOrDefault(id, 0))))
                .append(linea("Donaciones al árbol", String.valueOf(datos.donacionesPorJugador.getOrDefault(id, 0))))
                .append(linea("Carreras ganadas", String.valueOf(datos.victoriasCarrera.getOrDefault(id, 0))))
                .append(linea("Guerras de bolas ganadas", String.valueOf(datos.victoriasBolas.getOrDefault(id, 0))))
                .append(linea("Calendario", dia > 0 ? "día " + dia + " · /calendario" : "se abre el 1 de diciembre"));
        ctx.getSource().sendSuccess(() -> m, false);
        return 1;
    }

    private static int ayuda(CommandContext<CommandSourceStack> ctx) {
        MutableComponent m = GestorEvento.prefijo().append(Component.literal("Navidad en PastaLand").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(linea("/calendario", "abre el regalo de hoy (1 al 24 de diciembre)"))
                .append(linea("/navidad", "tu resumen: lista de Papá Noel, regalos, victorias"))
                .append(linea("/navidad ranking", "quién ha encontrado más regalos"))
                .append(linea("Regalos", "aparecen escondidos cerca de ti, ábrelos con clic"))
                .append(linea("Papá Noel", "cambia leche por galletas; pórtate bien para mejores tratos"))
                .append(linea("Árbol", "dona objetos con clic derecho; reparte todo en Nochebuena"))
                .append(linea("Muñeco de nieve", "constrúyelo y te dará suerte"));
        ctx.getSource().sendSuccess(() -> m, false);
        return 1;
    }

    private static int ranking(CommandContext<CommandSourceStack> ctx) {
        DatosEvento datos = DatosEvento.get();
        List<Map.Entry<String, Integer>> orden = new ArrayList<>(datos.regalosEncontrados.entrySet());
        orden.sort((a, b) -> b.getValue() - a.getValue());
        MutableComponent m = GestorEvento.prefijo().append(Component.literal("🎁 Ranking de regalos encontrados").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        if (orden.isEmpty()) m.append(Component.literal("\n Nadie ha encontrado regalos todavía.").withStyle(ChatFormatting.GRAY));
        for (int i = 0; i < Math.min(10, orden.size()); i++) {
            m.append(Component.literal("\n " + (i + 1) + ". ").withStyle(ChatFormatting.GRAY))
                    .append(Component.literal(datos.nombres.getOrDefault(orden.get(i).getKey(), "?")).withStyle(ChatFormatting.WHITE))
                    .append(Component.literal(" — " + orden.get(i).getValue()).withStyle(ChatFormatting.GOLD));
        }
        ctx.getSource().sendSuccess(() -> m, false);
        return 1;
    }

    private static Component linea(String clave, String valor) {
        return Component.literal("\n » ").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal(clave + ": ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(valor).withStyle(ChatFormatting.WHITE));
    }

    private static int ok(CommandContext<CommandSourceStack> ctx, String texto) {
        ctx.getSource().sendSuccess(() -> GestorEvento.prefijo().append(Component.literal(texto).withStyle(ChatFormatting.GREEN)), true);
        return 1;
    }

    private static int fallo(CommandContext<CommandSourceStack> ctx, String texto) {
        ctx.getSource().sendFailure(GestorEvento.prefijo().append(Component.literal(texto).withStyle(ChatFormatting.RED)));
        return 0;
    }
}
