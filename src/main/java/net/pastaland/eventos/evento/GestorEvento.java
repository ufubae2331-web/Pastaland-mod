package net.pastaland.eventos.evento;

import net.pastaland.eventos.funciones.Coleccionable;
import net.pastaland.eventos.funciones.RinconFoto;
import net.pastaland.eventos.funciones.MusicaZonas;
import net.pastaland.eventos.funciones.Chimeneas;
import net.pastaland.eventos.funciones.CasasIluminadas;
import net.pastaland.eventos.funciones.Mercadillo;
import net.pastaland.eventos.funciones.KrampusGigante;
import net.pastaland.eventos.funciones.RenosPerdidos;
import net.pastaland.eventos.funciones.Tesoros;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.config.ConfigEvento;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.funciones.Arbol;
import net.pastaland.eventos.funciones.BuenosMalos;
import net.pastaland.eventos.funciones.Calendario;
import net.pastaland.eventos.funciones.Carreras;
import net.pastaland.eventos.funciones.GuerraBolas;
import net.pastaland.eventos.funciones.Krampus;
import net.pastaland.eventos.funciones.Luces;
import net.pastaland.eventos.funciones.Regalos;
import net.pastaland.eventos.funciones.RudolphDorado;
import net.pastaland.eventos.funciones.Trineo;
import net.pastaland.eventos.funciones.Coro;
import net.pastaland.eventos.funciones.Duelo;
import net.pastaland.eventos.funciones.Duendes;
import net.pastaland.eventos.funciones.Misiones;
import net.pastaland.eventos.funciones.Resumen;

import java.time.MonthDay;
import java.time.ZonedDateTime;

/**
 * Cerebro del evento: decide si está activo, aplica o retira el clima invernal, mantiene la nevada
 * y acelera la acumulación de nieve alrededor de los jugadores.
 */
public final class GestorEvento {

    /** Duración de la nevada que se programa cada vez que hace falta (10 min de juego). */
    private static final int DURACION_NEVADA = 12_000;

    private static volatile boolean activo = false;
    /** Indica que el clima actual lo puso el evento, para despejarlo al terminar. */
    private static boolean nevadaForzada = false;
    private static int contadorTicks = 0;

    private GestorEvento() {
    }

    /** Contador de ticks del servidor usado por las animaciones. */
    public static int tick() {
        return contadorTicks;
    }

    /** Consultado desde los mixins: debe ser muy barato. */
    public static boolean activo() {
        return activo;
    }

    /** ¿Debería estar activo ahora mismo según el modo y la fecha? */
    public static boolean deberiaEstarActivo() {
        ConfigEvento config = PastaLandEventos.config();
        return switch (config.modo) {
            case ACTIVADO -> true;
            case DESACTIVADO -> false;
            case AUTO -> config.dentroDeFechas(MonthDay.from(config.ahora()));
        };
    }

    public static void alIniciarServidor(MinecraftServer server) {
        DatosEvento.cargar(server);
        activo = false;
        nevadaForzada = false;
        contadorTicks = 0;
        sincronizar(server, false);
    }

    public static void alDetenerServidor(MinecraftServer server) {
        // Se deja el clima tal cual estaba para no guardar en el mundo una nevada artificial eterna.
        if (activo && nevadaForzada) {
            despejar(server);
        }
        activo = false;
        ClimaInvernal.restaurar();
        PapaNoel.reiniciar();
        GorrosNavidad.olvidarPaquetes();
        Regalos.quitarTodos();
        Luces.quitarTodas();
        if (GuerraBolas.enCurso()) GuerraBolas.terminar(server);
        Duelo.alDetenerServidor(server);
        net.pastaland.eventos.krampus.Pesadilla.alDetener(server);
        DatosEvento.guardar();
    }

    public static void alTick(MinecraftServer server) {
        contadorTicks++;
        if (contadorTicks % 20 == 0) {
            sincronizar(server, true);
            if (activo) {
                mantenerNevada(server);
            }
        }
        if (activo) {
            ServerLevel overworld = server.overworld();
            acelerarAcumulacion(overworld);
            if (contadorTicks % 5 == 0) {
                enviarCopos(overworld);
            }
        }
        PapaNoel.alTick(server, contadorTicks);
        GorrosNavidad.alTick(server, contadorTicks);
        Regalos.alTick(server, contadorTicks);
        GuerraBolas.alTick(server);
        Krampus.alTick(server, contadorTicks);
        BuenosMalos.alTick(server);
        Trineo.alTick(server, contadorTicks);
        Carreras.alTick(server, contadorTicks);
        RudolphDorado.alTick(server, contadorTicks);
        Luces.alTick(server, contadorTicks);
        Duendes.alTick(server, contadorTicks);
        Coro.alTick(server, contadorTicks);
        Duelo.alTick(server, contadorTicks);
        Resumen.alTick(server, contadorTicks);
        Arbol.alTick(server, contadorTicks);
        Tesoros.alTick(server, contadorTicks);
        RenosPerdidos.alTick(server, contadorTicks);
        KrampusGigante.alTick(server, contadorTicks);
        Mercadillo.alTick(server, contadorTicks);
        CasasIluminadas.alTick(server, contadorTicks);
        Chimeneas.alTick(server, contadorTicks);
        MusicaZonas.alTick(server, contadorTicks);
        RinconFoto.alTick(server, contadorTicks);
        if (contadorTicks % 600 == 0) DatosEvento.guardarSiHaceFalta();
        AnoNuevo.alTick(server, contadorTicks);
    }

    /** Aplica el estado que corresponde. Devuelve true si hubo un cambio. */
    public static boolean sincronizar(MinecraftServer server, boolean anunciar) {
        boolean debe = deberiaEstarActivo();
        if (debe == activo) {
            return false;
        }
        if (debe) {
            activar(server, anunciar);
        } else {
            desactivar(server, anunciar);
        }
        return true;
    }

    private static void activar(MinecraftServer server, boolean anunciar) {
        ClimaInvernal.aplicar(server);
        activo = true;
        mantenerNevada(server);
        PaqueteRecursos.enviarATodos(server);
        Coleccionable.alActivar(server);
        PastaLandEventos.LOGGER.info("Evento de Navidad y Año Nuevo ACTIVADO");
        if (anunciar) {
            for (ServerPlayer jugador : server.getPlayerList().getPlayers()) {
                titulo(jugador,
                        Component.literal("❄ ¡Felices Fiestas! ❄").withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD),
                        Component.literal("Ha llegado el invierno a PastaLand").withStyle(ChatFormatting.WHITE));
                jugador.level().playSound(null, jugador.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.MASTER, 1.0F, 1.2F);
            }
            server.getPlayerList().broadcastSystemMessage(prefijo()
                    .append(Component.literal("¡El evento de Navidad y Año Nuevo ha comenzado! ").withStyle(ChatFormatting.WHITE))
                    .append(Component.literal("Si en tu zona ves lluvia en vez de nieve, sal y vuelve a entrar al servidor.")
                            .withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC)), false);
        }
    }

    private static void desactivar(MinecraftServer server, boolean anunciar) {
        activo = false;
        ClimaInvernal.restaurar();
        if (nevadaForzada) {
            despejar(server);
        }
        PapaNoel.despedirTodos();
        PaqueteRecursos.retirarATodos(server);
        GorrosNavidad.olvidarPaquetes();
        Regalos.quitarTodos();
        if (GuerraBolas.enCurso()) GuerraBolas.terminar(server);
        net.pastaland.eventos.funciones.Tesoros.premiarSemanas(server, true); // la última semana también se paga
        KrampusGigante.cancelar(server);
        PastaLandEventos.LOGGER.info("Evento de Navidad y Año Nuevo DESACTIVADO");
        if (anunciar) {
            server.getPlayerList().broadcastSystemMessage(prefijo()
                    .append(Component.literal("El evento de invierno ha terminado. ¡Gracias por celebrarlo en PastaLand!")
                            .withStyle(ChatFormatting.WHITE)), false);
        }
        if (anunciar && PastaLandEventos.config().modo == ConfigEvento.Modo.AUTO) {
            Resumen.alTerminarEvento(server);
        }
    }

    public static void alConectarJugador(ServerPlayer jugador) {
        if (net.pastaland.eventos.datos.DatosEvento.bloqueado() && jugador.level().getServer().getPlayerList().isOp(jugador.nameAndId())) {
            jugador.sendSystemMessage(prefijo().append(Component.literal("⚠ Los datos de eventos no se pudieron leer al arrancar. "
                    + "No se tocó el archivo original; revisá pastaland-respaldos/ en la carpeta del mundo.").withStyle(ChatFormatting.RED)));
        }
        Calendario.alConectar(jugador);
        Duelo.alConectar(jugador);
        Arbol.entregarPendientes(jugador);
        if (!activo) {
            return;
        }
        DatosEvento.get().participantes.add(jugador.getUUID().toString());
        DatosEvento.marcar();
        PaqueteRecursos.enviar(jugador);
        Misiones.alConectar(jugador);
        Coleccionable.alConectar(jugador);
        if (PastaLandEventos.config().busquedaTesoro && !DatosEvento.get().tesoros.isEmpty()) jugador.sendSystemMessage(Tesoros.lista(jugador));
        if (RenosPerdidos.enCurso()) jugador.sendSystemMessage(RenosPerdidos.lista(jugador));
        jugador.sendSystemMessage(prefijo()
                .append(Component.literal("¡Felices fiestas, ").withStyle(ChatFormatting.WHITE))
                .append(Component.literal(jugador.getGameProfile().name()).withStyle(ChatFormatting.GOLD))
                .append(Component.literal("! El evento de invierno está activo. ❄").withStyle(ChatFormatting.WHITE)));
    }

    // ---- Nevada --------------------------------------------------------------------------

    private static void mantenerNevada(MinecraftServer server) {
        if (!PastaLandEventos.config().nevadaContinua) {
            return;
        }
        ServerLevel overworld = server.overworld();
        if (!overworld.isRaining()) {
            overworld.setWeatherParameters(0, DURACION_NEVADA, true, false);
            nevadaForzada = true;
        }
    }

    private static void despejar(MinecraftServer server) {
        server.overworld().setWeatherParameters(DURACION_NEVADA, 0, false, false);
        nevadaForzada = false;
    }

    /**
     * Vanilla elige una columna al azar por chunk cada 16 ticks aprox., así que cubrir el mapa de nieve
     * tardaría muchísimo. Aquí se ejecuta la misma rutina vanilla ({@code tickPrecipitation}) en columnas
     * extra cerca de cada jugador, respetando todas sus reglas (gamerule de altura de nieve, luz, bloques, etc.).
     */
    private static void acelerarAcumulacion(ServerLevel level) {
        ConfigEvento config = PastaLandEventos.config();
        if (config.aceleradorNieve <= 0 || !level.isRaining()) {
            return;
        }
        RandomSource random = level.getRandom();
        int radio = config.radioAcelerador;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (ServerPlayer jugador : level.players()) {
            if (jugador.isSpectator()) {
                continue;
            }
            int baseX = jugador.getBlockX();
            int baseZ = jugador.getBlockZ();
            for (int i = 0; i < config.aceleradorNieve; i++) {
                pos.set(baseX + random.nextInt(radio * 2 + 1) - radio, level.getMinY(), baseZ + random.nextInt(radio * 2 + 1) - radio);
                if (level.isLoaded(pos)) {
                    level.tickPrecipitation(pos.immutable());
                }
            }
        }
    }

    /** Copos visibles al instante para los jugadores al aire libre, aunque no hayan reconectado. */
    private static void enviarCopos(ServerLevel level) {
        if (!PastaLandEventos.config().particulasCopos) {
            return;
        }
        for (ServerPlayer jugador : level.players()) {
            BlockPos cabeza = jugador.blockPosition().above();
            if (!level.canSeeSky(cabeza)) {
                continue;
            }
            level.sendParticles(jugador, ParticleTypes.SNOWFLAKE, false, false,
                    jugador.getX(), jugador.getY() + 7.0, jugador.getZ(),
                    10, 9.0, 3.0, 9.0, 0.0);
        }
    }

    // ---- Utilidades de mensajes ----------------------------------------------------------

    public static net.minecraft.network.chat.MutableComponent prefijo() {
        return Component.literal("[").withStyle(ChatFormatting.DARK_GRAY)
                .append(Component.literal("PastaLand").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal("] ").withStyle(ChatFormatting.DARK_GRAY));
    }

    public static void titulo(ServerPlayer jugador, Component titulo, Component subtitulo) {
        jugador.connection.send(new ClientboundSetTitlesAnimationPacket(10, 70, 20));
        jugador.connection.send(new ClientboundSetSubtitleTextPacket(subtitulo));
        jugador.connection.send(new ClientboundSetTitleTextPacket(titulo));
    }
}
