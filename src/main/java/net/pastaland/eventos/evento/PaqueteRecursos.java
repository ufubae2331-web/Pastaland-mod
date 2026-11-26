package net.pastaland.eventos.evento;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundResourcePackPopPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.config.ConfigEvento;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Paquete de recursos de Navidad (traje de Papá Noel). Se envía a los jugadores solo mientras dura el
 * evento y se retira al terminar, así el resto del año el comerciante ambulante se ve normal.
 * <p>
 * El paquete va dentro del mod. Al arrancar se copia a {@code config/pastaland-eventos/PastaLand-Navidad.zip}
 * para que el administrador lo suba a una web y ponga el enlace en {@code paqueteUrl}.
 */
public final class PaqueteRecursos {

    private static final String RECURSO = "/pastaland_eventos/PastaLand-Navidad.zip";
    public static final UUID ID = UUID.nameUUIDFromBytes("pastaland:navidad".getBytes());
    public static final Path EXPORTADO = FabricLoader.getInstance().getConfigDir()
            .resolve("pastaland-eventos").resolve("PastaLand-Navidad.zip");

    private static String sha1Incluido = "";

    private PaqueteRecursos() {
    }

    /** Copia el paquete incluido a la carpeta config y calcula su SHA-1. */
    public static void exportar() {
        try (InputStream in = PaqueteRecursos.class.getResourceAsStream(RECURSO)) {
            if (in == null) {
                PastaLandEventos.LOGGER.error("No se encontró el paquete de Navidad dentro del mod");
                return;
            }
            byte[] datos = in.readAllBytes();
            sha1Incluido = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(datos));
            Files.createDirectories(EXPORTADO.getParent());
            if (Files.notExists(EXPORTADO) || !Arrays.equals(Files.readAllBytes(EXPORTADO), datos)) {
                Files.write(EXPORTADO, datos);
            }
            if (PastaLandEventos.config().paqueteUrl.isEmpty()) {
                PastaLandEventos.LOGGER.warn("Papá Noel no tendrá traje hasta que subas {} a una web y pongas el enlace "
                        + "en 'paqueteUrl' (config/pastaland-eventos.json). SHA-1: {}", EXPORTADO, sha1Incluido);
            }
        } catch (IOException | NoSuchAlgorithmException e) {
            PastaLandEventos.LOGGER.error("No se pudo exportar el paquete de Navidad", e);
        }
    }

    public static String sha1() {
        String configurado = PastaLandEventos.config().paqueteSha1;
        return configurado.isEmpty() ? sha1Incluido : configurado;
    }

    public static String sha1Incluido() {
        return sha1Incluido;
    }

    /**
     * ¿Hay enlace al paquete? El paquete lleva el traje de Papá Noel, los gorros, los renos, el Krampus y la
     * música, así que se envía siempre que haya enlace, aunque alguna de esas funciones esté apagada.
     */
    public static boolean configurado() {
        return !PastaLandEventos.config().paqueteUrl.isEmpty();
    }

    public static void enviar(ServerPlayer jugador) {
        if (!configurado()) {
            return;
        }
        ESTADOS.put(jugador.getUUID(), "enviado, esperando respuesta");
        ConfigEvento config = PastaLandEventos.config();
        Component aviso = Component.literal("PastaLand · Navidad\n").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Acepta este paquete para ver a Papá Noel con su traje. Se quita solo al terminar el evento.")
                        .withStyle(ChatFormatting.WHITE));
        jugador.connection.send(new ClientboundResourcePackPushPacket(ID, config.paqueteUrl, sha1(), config.paqueteObligatorio, Optional.of(aviso)));
    }

    public static void enviarATodos(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(PaqueteRecursos::enviar);
    }

    // ---- Diagnóstico -----------------------------------------------------------------------

    /** Estado del paquete de cada jugador conectado, para /pastaland navidad estado. */
    private static final Map<UUID, String> ESTADOS = new ConcurrentHashMap<>();
    /** Resultado de comprobar el enlace: null = sin comprobar todavía. */
    private static volatile String verificacion = null;
    private static volatile boolean verificacionOk = false;

    public static String estadoDe(UUID jugador) {
        return ESTADOS.getOrDefault(jugador, "no enviado");
    }

    public static void olvidar(UUID jugador) {
        ESTADOS.remove(jugador);
    }

    public static String verificacion() {
        return verificacion;
    }

    public static boolean verificacionOk() {
        return verificacionOk;
    }

    /** Respuesta del juego del jugador al paquete: se guarda y, si falló, se le explica por qué. */
    public static void respuesta(ServerPlayer jugador, ServerboundResourcePackPacket.Action accion) {
        String estado;
        net.minecraft.network.chat.MutableComponent explicacion = null;
        switch (accion) {
            case ACCEPTED -> estado = "aceptado, descargando…";
            case DOWNLOADED -> estado = "descargado, cargando…";
            case SUCCESSFULLY_LOADED -> estado = "cargado ✔";
            case DECLINED -> {
                estado = "rechazado";
                explicacion = Component.literal("Rechazaste el paquete de Navidad, así que no verás trajes, gorros ni renos. "
                        + "Para activarlo: sal del servidor, en la lista de servidores pulsa Editar → «Paquetes de recursos del "
                        + "servidor: Activado» y vuelve a entrar.");
            }
            case FAILED_DOWNLOAD -> {
                estado = "falló la descarga";
                explicacion = Component.literal("No se pudo descargar o comprobar el paquete de Navidad. Avisa a un OP: "
                        + "probablemente el enlace no es de descarga directa o el .zip subido no es el de esta versión del mod.");
            }
            case INVALID_URL -> {
                estado = "enlace no válido";
                explicacion = Component.literal("El enlace del paquete de Navidad no es válido. Avisa a un OP.");
            }
            case FAILED_RELOAD -> {
                estado = "falló al cargar";
                explicacion = Component.literal("Tu juego no pudo cargar el paquete de Navidad. Prueba a salir y volver a entrar.");
            }
            case DISCARDED -> estado = "descartado";
            default -> estado = accion.name().toLowerCase(java.util.Locale.ROOT);
        }
        ESTADOS.put(jugador.getUUID(), estado);
        if (explicacion != null) {
            jugador.sendSystemMessage(GestorEvento.prefijo().append(explicacion.withStyle(ChatFormatting.RED)));
            PastaLandEventos.LOGGER.warn("Paquete de Navidad de {}: {}", jugador.getGameProfile().name(), estado);
        }
    }

    /**
     * Descarga el enlace en segundo plano y comprueba que es exactamente el paquete de esta versión del mod.
     * Avisa en la consola y a los OPs conectados. Así se detecta un enlace que no es de descarga directa o un
     * .zip de otra versión, que son los dos errores más habituales.
     */
    public static void verificar(MinecraftServer server) {
        String url = PastaLandEventos.config().paqueteUrl;
        if (url.isEmpty()) {
            verificacion = null;
            return;
        }
        verificacion = "comprobando el enlace…";
        verificacionOk = false;
        HttpClient cliente = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(Duration.ofSeconds(15)).build();
        HttpRequest peticion;
        try {
            peticion = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60))
                    .header("User-Agent", "PastaLandEventos").GET().build();
        } catch (IllegalArgumentException e) {
            resultado(server, false, "el enlace no es válido (" + e.getMessage() + ")");
            return;
        }
        cliente.sendAsync(peticion, HttpResponse.BodyHandlers.ofByteArray()).whenComplete((respuesta, error) -> {
            if (error != null) {
                resultado(server, false, "no se pudo descargar (" + error.getClass().getSimpleName() + "). Revisa el enlace.");
                return;
            }
            if (respuesta.statusCode() != 200) {
                resultado(server, false, "el enlace responde con error " + respuesta.statusCode() + ".");
                return;
            }
            byte[] datos = respuesta.body();
            if (datos.length < 4 || datos[0] != 'P' || datos[1] != 'K') {
                resultado(server, false, "el enlace no descarga un .zip sino una página web. Usa el enlace de DESCARGA DIRECTA "
                        + "(en mc-packs.net, el «Download URL»).");
                return;
            }
            try {
                String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(datos));
                if (sha.equals(sha1())) {
                    resultado(server, true, "correcto ✔ (es el paquete de esta versión)");
                } else {
                    resultado(server, false, "el .zip del enlace NO es el de esta versión del mod, y los jugadores lo rechazarán. "
                            + "Sube el archivo config/pastaland-eventos/PastaLand-Navidad.zip del servidor y pon el enlace nuevo.");
                }
            } catch (NoSuchAlgorithmException e) {
                resultado(server, false, "no se pudo comprobar.");
            }
        });
    }

    private static void resultado(MinecraftServer server, boolean ok, String texto) {
        verificacion = texto;
        verificacionOk = ok;
        if (ok) PastaLandEventos.LOGGER.info("Paquete de Navidad: {}", texto);
        else PastaLandEventos.LOGGER.warn("Paquete de Navidad: {}", texto);
        server.execute(() -> {
            Component msg = GestorEvento.prefijo().append(Component.literal("Paquete de Navidad: " + texto)
                    .withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
            for (ServerPlayer j : server.getPlayerList().getPlayers()) {
                if (server.getPlayerList().isOp(j.nameAndId())) j.sendSystemMessage(msg);
            }
        });
    }

    public static void retirarATodos(MinecraftServer server) {
        for (ServerPlayer jugador : server.getPlayerList().getPlayers()) {
            jugador.connection.send(new ClientboundResourcePackPopPacket(Optional.of(ID)));
        }
    }
}
