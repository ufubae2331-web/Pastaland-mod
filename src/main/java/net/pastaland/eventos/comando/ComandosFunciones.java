package net.pastaland.eventos.comando;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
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
import net.pastaland.eventos.funciones.AmigoInvisible;
import net.pastaland.eventos.funciones.Concurso;
import net.pastaland.eventos.funciones.Duelo;
import net.pastaland.eventos.funciones.Misiones;
import net.pastaland.eventos.funciones.Resumen;
import net.pastaland.eventos.funciones.BuenosMalos;
import net.pastaland.eventos.funciones.Calendario;
import net.pastaland.eventos.funciones.Carreras;
import net.pastaland.eventos.funciones.GuerraBolas;
import net.pastaland.eventos.funciones.Krampus;
import net.pastaland.eventos.funciones.Regalos;
import net.pastaland.eventos.funciones.RudolphDorado;
import net.pastaland.eventos.funciones.Trineo;
import net.pastaland.eventos.panel.PanelOp;
import net.pastaland.eventos.panel.PanelExtras;
import net.pastaland.eventos.funciones.CasasIluminadas;
import net.pastaland.eventos.funciones.Chimeneas;
import net.pastaland.eventos.funciones.Coleccionable;
import net.pastaland.eventos.funciones.KrampusGigante;
import net.pastaland.eventos.funciones.Mercadillo;
import net.pastaland.eventos.funciones.Premios;
import net.pastaland.eventos.funciones.RenosPerdidos;
import net.pastaland.eventos.funciones.RinconFoto;
import net.pastaland.eventos.funciones.Tesoros;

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
                        Calendario.abrirVentana(ctx.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("misiones").executes(ctx -> decir(ctx, Misiones.lista(ctx.getSource().getPlayerOrException()))))
                .then(Commands.literal("amigo").executes(ctx -> decir(ctx, AmigoInvisible.info(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("regalar").executes(ctx -> decir(ctx, AmigoInvisible.regalar(ctx.getSource().getPlayerOrException())))))
                .then(Commands.literal("concurso").executes(ctx -> {
                            Concurso.abrir(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("inscribirme").executes(ctx -> decir(ctx, Concurso.inscribirme(ctx.getSource().getPlayerOrException()))))
                        .then(Commands.literal("volver").executes(ctx -> decir(ctx, Concurso.volver(ctx.getSource().getPlayerOrException())))))
                .then(Commands.literal("duelo")
                        .then(Commands.literal("unirme").executes(ctx -> decir(ctx, Duelo.unirme(ctx.getSource().getPlayerOrException()))))));

        // ---- Actividades nuevas (todos) ----
        d.register(Commands.literal("navidad")
                .then(Commands.literal("tesoros").executes(ctx -> decir(ctx, Tesoros.lista(ctx.getSource().getPlayerOrException()))))
                .then(Commands.literal("renos").executes(ctx -> decir(ctx, RenosPerdidos.lista(ctx.getSource().getPlayerOrException()))))
                .then(Commands.literal("mercadillo").executes(ctx -> resultado(ctx, Mercadillo.abrirDesdeComando(ctx.getSource().getPlayerOrException()), null)))
                .then(Commands.literal("diario").executes(ctx -> resultado(ctx, Resumen.diario(ctx.getSource().getPlayerOrException()), null)))
                .then(Commands.literal("casas").executes(ctx -> decir(ctx, CasasIluminadas.lista(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("inscribir").executes(ctx -> resultado(ctx, CasasIluminadas.registrar(ctx.getSource().getPlayerOrException()),
                                "💡 Tu casa quedó inscrita aquí. Por la noche saldrán destellos encima para que te encuentren.")))
                        .then(Commands.literal("quitar").executes(ctx -> resultado(ctx, CasasIluminadas.quitarMia(ctx.getSource().getPlayerOrException()),
                                "Tu casa ya no participa.")))
                        .then(Commands.literal("votar").executes(ctx -> resultado(ctx, CasasIluminadas.votar(ctx.getSource().getPlayerOrException()), null)))));

        // ---- Actividades nuevas (OP) ----
        d.register(Commands.literal("pastaland")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("respaldo").executes(ctx -> {
                    var srv = ctx.getSource().getServer();
                    net.pastaland.eventos.datos.DatosEvento.guardar();
                    var copia = net.pastaland.eventos.datos.Respaldos.copiar(
                            srv.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("pastaland-eventos-datos.json"), "manual");
                    var reg = net.pastaland.eventos.datos.Respaldos.registro(srv);
                    return ok(ctx, (copia != null ? "Copia guardada en pastaland-respaldos/" + copia.getFileName() : "No había datos que copiar")
                            + (reg != null ? " · registro legible en " + reg.getFileName() : " · no se pudo escribir el registro"));
                }))
                .then(Commands.literal("extras").executes(ctx -> {
                    PanelExtras.abrir(ctx.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("tesoros")
                        .then(Commands.literal("nuevos").executes(ctx -> {
                            Tesoros.regenerar();
                            return ok(ctx, "🧭 En un segundo se esconden tesoros nuevos.");
                        })))
                .then(Commands.literal("renos")
                        .then(Commands.literal("empezar").executes(ctx -> resultado(ctx, RenosPerdidos.empezar(ctx.getSource().getServer()), null)))
                        .then(Commands.literal("reiniciar").executes(ctx -> {
                            RenosPerdidos.reiniciar();
                            return ok(ctx, "🦌 Renos reiniciados: puedes volver a lanzar la búsqueda.");
                        })))
                .then(Commands.literal("krampus-gigante")
                        .then(Commands.literal("empezar").executes(ctx -> resultado(ctx, (ctx.getSource().getPlayer() != null ? KrampusGigante.empezar(ctx.getSource().getPlayer()) : KrampusGigante.empezar(ctx.getSource().getServer())), null)))
                        .then(Commands.literal("cancelar").executes(ctx -> {
                            KrampusGigante.cancelar(ctx.getSource().getServer());
                            return ok(ctx, "Krampus Gigante cancelado.");
                        })))
                .then(Commands.literal("pesadilla")
                        .then(Commands.literal("abrir").executes(ctx -> {
                                    net.pastaland.eventos.krampus.Pesadilla.proximaDificil(false);
                                    return resultado(ctx, KrampusGigante.empezar(ctx.getSource().getPlayerOrException()), "Portal abierto.");
                                })
                                .then(Commands.literal("normal").executes(ctx -> {
                                    net.pastaland.eventos.krampus.Pesadilla.proximaDificil(false);
                                    return resultado(ctx, KrampusGigante.empezar(ctx.getSource().getPlayerOrException()), "Portal abierto (modo normal).");
                                }))
                                .then(Commands.literal("pesadilla").executes(ctx -> {
                                    net.pastaland.eventos.krampus.Pesadilla.proximaDificil(true);
                                    return resultado(ctx, KrampusGigante.empezar(ctx.getSource().getPlayerOrException()), "Portal abierto en ☠ modo pesadilla.");
                                })))
                        .then(Commands.literal("cancelar").executes(ctx -> {
                            KrampusGigante.cancelar(ctx.getSource().getServer());
                            return ok(ctx, "Pesadilla cancelada: todos vuelven a casa.");
                        }))
                        .then(Commands.literal("saltar").executes(ctx -> ok(ctx, net.pastaland.eventos.krampus.Pesadilla.saltar(ctx.getSource().getServer()))))
                        .then(Commands.literal("estado").executes(ctx -> ok(ctx, "Pesadilla: " + net.pastaland.eventos.krampus.Pesadilla.estado())))
                        .then(Commands.literal("acertijo")
                                .then(Commands.literal("melodia").executes(ctx -> ok(ctx, net.pastaland.eventos.krampus.Pesadilla.forzarAcertijo("MELODIA"))))
                                .then(Commands.literal("codigo").executes(ctx -> ok(ctx, net.pastaland.eventos.krampus.Pesadilla.forzarAcertijo("CODIGO"))))
                                .then(Commands.literal("cuadros").executes(ctx -> ok(ctx, net.pastaland.eventos.krampus.Pesadilla.forzarAcertijo("CUADROS"))))
                                .then(Commands.literal("azar").executes(ctx -> ok(ctx, net.pastaland.eventos.krampus.Pesadilla.forzarAcertijo(null)))))
                        .then(Commands.literal("modelo").executes(ctx -> {
                            net.pastaland.eventos.krampus.Pesadilla.verModelo(ctx.getSource().getPlayerOrException());
                            return ok(ctx, "El Krampus hace todas sus animaciones delante de ti.");
                        })))
                .then(Commands.literal("mercadillo")
                        .then(Commands.literal("aqui").executes(ctx -> resultado(ctx, Mercadillo.colocar(ctx.getSource().getPlayerOrException()),
                                "🎪 Puesto del mercadillo colocado aquí.")))
                        .then(Commands.literal("quitar").executes(ctx -> {
                            Mercadillo.quitar();
                            return ok(ctx, "Puesto del mercadillo quitado (el mercadillo sigue abierto con /navidad mercadillo).");
                        })))
                .then(Commands.literal("casas")
                        .then(Commands.literal("terminar").executes(ctx -> resultado(ctx, CasasIluminadas.terminar(ctx.getSource().getServer()), null)))
                        .then(Commands.literal("borrar-cartel").executes(ctx -> {
                            CasasIluminadas.borrarGanador();
                            return ok(ctx, "Cartel del spawn borrado.");
                        })))
                .then(Commands.literal("chimeneas").executes(ctx -> {
                    int n = Chimeneas.bajarPorChimeneas(ctx.getSource().getServer());
                    return n > 0 ? ok(ctx, "🎅 Papá Noel bajará por " + n + " chimeneas.")
                            : fallo(ctx, "No hay fogatas encendidas cerca de ningún jugador.");
                }))
                .then(Commands.literal("foto")
                        .then(Commands.literal("aqui").executes(ctx -> resultado(ctx, RinconFoto.colocar(ctx.getSource().getPlayerOrException()),
                                "📸 Rincón de la foto colocado: el fondo queda 3 bloques delante de donde miras.")))
                        .then(Commands.literal("quitar").executes(ctx -> {
                            RinconFoto.quitar();
                            return ok(ctx, "Rincón de la foto quitado.");
                        })))
                .then(Commands.literal("coleccion").executes(ctx -> {
                    Premios.dar(ctx.getSource().getPlayerOrException(), Coleccionable.bola(Resumen.anoEvento()));
                    return ok(ctx, "✨ Te di una bola de colección (para probar).");
                })));

        // ---- Actividades (OP) ----
        d.register(Commands.literal("pastaland")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("amigo")
                        .then(Commands.literal("sortear").executes(ctx -> resultado(ctx, AmigoInvisible.sortear(ctx.getSource().getServer()), null)))
                        .then(Commands.literal("estado").executes(ctx -> decir(ctx, AmigoInvisible.estado())))
                        .then(Commands.literal("revelar").executes(ctx -> {
                            if (!AmigoInvisible.enCurso()) return fallo(ctx, "No hay amigo invisible en marcha.");
                            AmigoInvisible.revelar(ctx.getSource().getServer());
                            return 1;
                        }))
                        .then(Commands.literal("cancelar").executes(ctx -> {
                            AmigoInvisible.cancelar(ctx.getSource().getServer());
                            return ok(ctx, "🎁 Amigo invisible cancelado: los regalos vuelven a quien los dio.");
                        })))
                .then(Commands.literal("concurso")
                        .then(Commands.literal("empezar").then(Commands.argument("tema", StringArgumentType.greedyString())
                                .executes(ctx -> resultado(ctx, Concurso.empezar(ctx.getSource().getServer(), StringArgumentType.getString(ctx, "tema")), null))))
                        .then(Commands.literal("votacion").executes(ctx -> resultado(ctx, Concurso.abrirVotacion(ctx.getSource().getServer()), null)))
                        .then(Commands.literal("terminar").executes(ctx -> resultado(ctx, Concurso.terminar(ctx.getSource().getServer()), null)))
                        .then(Commands.literal("cancelar").executes(ctx -> {
                            Concurso.cancelar();
                            return ok(ctx, "🏆 Concurso cancelado.");
                        })))
                .then(Commands.literal("duelo")
                        .then(Commands.literal("arena").executes(ctx -> resultado(ctx, Duelo.marcarArena(ctx.getSource().getPlayerOrException()),
                                "🔨 Arena marcada aquí. Las parcelas (11×11) se colocan en fila hacia el este: deja sitio llano y despejado.")))
                        .then(Commands.literal("empezar").executes(ctx -> resultado(ctx, Duelo.empezar(ctx.getSource().getServer(), 10), null))
                                .then(Commands.argument("minutos", IntegerArgumentType.integer(2, 60))
                                        .executes(ctx -> resultado(ctx, Duelo.empezar(ctx.getSource().getServer(), IntegerArgumentType.getInteger(ctx, "minutos")), null))))
                        .then(Commands.literal("terminar").executes(ctx -> {
                            Duelo.terminarConstruccion(ctx.getSource().getServer(), true);
                            return 1;
                        })))
                .then(Commands.literal("coro").executes(ctx -> resultado(ctx,
                        net.pastaland.eventos.funciones.Coro.forzar(ctx.getSource().getPlayerOrException()), "🎶 ¡El coro empieza a cantar!")))
                .then(Commands.literal("resumen")
                        .then(Commands.literal("ceremonia").executes(ctx -> resultado(ctx, Resumen.empezar(ctx.getSource().getServer()), null)))
                        .then(Commands.literal("vista").executes(ctx -> {
                            Resumen.vistaPrevia(ctx.getSource().getPlayerOrException());
                            return ok(ctx, "📖 Te di tu libro con los datos de ahora (vista previa, sin ceremonia).");
                        }))
                        .then(Commands.literal("borrar-salon").executes(ctx -> {
                            Resumen.borrarSalon();
                            return ok(ctx, "🏆 Salón de la fama borrado.");
                        }))));
    }

    private static int decir(CommandContext<CommandSourceStack> ctx, Component c) {
        ctx.getSource().sendSuccess(() -> c, false);
        return 1;
    }

    /** Muestra el error si lo hay, o el mensaje de éxito (si no es null). */
    private static int resultado(CommandContext<CommandSourceStack> ctx, String error, String exito) {
        if (error != null) return fallo(ctx, error);
        if (exito != null) return ok(ctx, exito);
        return 1;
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
                .append(linea("Muñeco de nieve", "constrúyelo y te dará suerte"))
                .append(linea("/navidad misiones", "3 misiones nuevas cada día"))
                .append(linea("Duendes", "en las aldeas: clic derecho para ver su encargo"))
                .append(linea("/navidad amigo", "a quién le regalas en el amigo invisible"))
                .append(linea("/navidad concurso", "visitar y votar las obras del concurso"))
                .append(linea("/navidad duelo unirme", "apuntarte al duelo de construcción"))
                .append(linea("/navidad tesoros", "pistas de los tesoros escondidos de hoy"))
                .append(linea("/navidad renos", "busca los renos perdidos de Papá Noel"))
                .append(linea("/navidad mercadillo", "qué se puede comprar con galletas de Papá Noel"))
                .append(linea("/navidad casas", "concurso de casas iluminadas: inscríbete y vota"))
                .append(linea("/navidad diario", "tu diario de Navidad (lo que hiciste cada día)"))
                .append(linea("Noche del Krampus", "algunas noches: derrota 2 Krampus y sobrevive (sin dormir)"))
                .append(linea("Pesadilla", "el 31 a las 22 h: un portal lleva al jefe final"));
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
