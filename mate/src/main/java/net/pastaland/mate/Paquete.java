package net.pastaland.mate;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Paquete de recursos del mate (modelos del mate, el termo y la yerba). Se envía a todos los jugadores al
 * entrar, todo el año. El paquete va dentro del mod y se copia a {@code config/pastaland-mate/} para subirlo
 * a una web; el enlace se pone con {@code /mate paquete <enlace>}.
 */
public final class Paquete {

    private static final String RECURSO = "/pastaland_mate/PastaLand-Mate.zip";
    public static final UUID ID = UUID.nameUUIDFromBytes("pastaland:mate".getBytes());
    public static final Path EXPORTADO = FabricLoader.getInstance().getConfigDir().resolve("pastaland-mate").resolve("PastaLand-Mate.zip");

    private static String sha1 = "";
    private static final Map<UUID, String> ESTADOS = new ConcurrentHashMap<>();
    private static volatile String verificacion = null;
    private static volatile boolean verificacionOk = false;

    private Paquete() {
    }

    public static void exportar() {
        try (InputStream in = Paquete.class.getResourceAsStream(RECURSO)) {
            if (in == null) {
                PastaLandMate.LOGGER.error("No se encontró el paquete del mate dentro del mod");
                return;
            }
            byte[] datos = in.readAllBytes();
            sha1 = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(datos));
            Files.createDirectories(EXPORTADO.getParent());
            if (Files.notExists(EXPORTADO) || !Arrays.equals(Files.readAllBytes(EXPORTADO), datos)) {
                Files.write(EXPORTADO, datos);
            }
            if (PastaLandMate.config().paqueteUrl.isEmpty()) {
                PastaLandMate.LOGGER.warn("El mate no tendrá su aspecto hasta que subas {} a una web y uses /mate paquete <enlace>", EXPORTADO);
            }
        } catch (IOException | NoSuchAlgorithmException e) {
            PastaLandMate.LOGGER.error("No se pudo exportar el paquete del mate", e);
        }
    }

    public static boolean configurado() {
        return !PastaLandMate.config().paqueteUrl.isEmpty();
    }

    public static void enviar(ServerPlayer j) {
        if (!configurado()) return;
        ESTADOS.put(j.getUUID(), "enviado, esperando respuesta");
        Component aviso = Component.literal("PastaLand · Mate\n").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD)
                .append(Component.literal("Acepta este paquete para ver el mate, el termo y la yerba.").withStyle(ChatFormatting.WHITE));
        j.connection.send(new ClientboundResourcePackPushPacket(ID, PastaLandMate.config().paqueteUrl, sha1,
                PastaLandMate.config().paqueteObligatorio, Optional.of(aviso)));
    }

    public static void enviarATodos(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(Paquete::enviar);
    }

    public static String estadoDe(UUID id) {
        return ESTADOS.getOrDefault(id, "no enviado");
    }

    public static void olvidar(UUID id) {
        ESTADOS.remove(id);
    }

    public static String verificacion() {
        return verificacion;
    }

    public static boolean verificacionOk() {
        return verificacionOk;
    }

    /** Respuesta del juego del jugador al paquete. Si falló, se le explica por qué. */
    public static void respuesta(ServerPlayer j, ServerboundResourcePackPacket.Action accion) {
        String estado;
        String explicacion = null;
        switch (accion) {
            case ACCEPTED -> estado = "aceptado, descargando…";
            case DOWNLOADED -> estado = "descargado, cargando…";
            case SUCCESSFULLY_LOADED -> estado = "cargado ✔";
            case DECLINED -> {
                estado = "rechazado";
                explicacion = "Rechazaste el paquete del mate, así que lo verás como una patata. Para activarlo: en la lista de "
                        + "servidores pulsa Editar → «Paquetes de recursos del servidor: Activado» y vuelve a entrar.";
            }
            case FAILED_DOWNLOAD -> {
                estado = "falló la descarga";
                explicacion = "No se pudo descargar el paquete del mate. Avisa a un OP (puede que el enlace no sea el correcto).";
            }
            case INVALID_URL -> {
                estado = "enlace no válido";
                explicacion = "El enlace del paquete del mate no es válido. Avisa a un OP.";
            }
            case FAILED_RELOAD -> {
                estado = "falló al cargar";
                explicacion = "Tu juego no pudo cargar el paquete del mate. Prueba a salir y volver a entrar.";
            }
            case DISCARDED -> estado = "descartado";
            default -> estado = accion.name().toLowerCase(java.util.Locale.ROOT);
        }
        ESTADOS.put(j.getUUID(), estado);
        if (explicacion != null) {
            j.sendSystemMessage(Component.literal("[Mate] ").withStyle(ChatFormatting.GREEN)
                    .append(Component.literal(explicacion).withStyle(ChatFormatting.RED)));
        }
    }

    /** Descarga el enlace en segundo plano y comprueba que es exactamente el paquete de esta versión. */
    public static void verificar(MinecraftServer server) {
        String url = PastaLandMate.config().paqueteUrl;
        if (url.isEmpty()) {
            verificacion = null;
            return;
        }
        verificacion = "comprobando el enlace…";
        verificacionOk = false;
        HttpRequest peticion;
        try {
            peticion = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(60))
                    .header("User-Agent", "PastaLandMate").GET().build();
        } catch (IllegalArgumentException e) {
            resultado(server, false, "el enlace no es válido.");
            return;
        }
        HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build()
                .sendAsync(peticion, HttpResponse.BodyHandlers.ofByteArray()).whenComplete((r, error) -> {
                    if (error != null) {
                        resultado(server, false, "no se pudo descargar (" + error.getClass().getSimpleName() + "). Revisa el enlace.");
                    } else if (r.statusCode() != 200) {
                        resultado(server, false, "el enlace responde con error " + r.statusCode() + ".");
                    } else if (r.body().length < 4 || r.body()[0] != 'P' || r.body()[1] != 'K') {
                        resultado(server, false, "el enlace no descarga un .zip sino una página web. Usa el enlace de DESCARGA DIRECTA "
                                + "(en mc-packs.net, el «Download URL»).");
                    } else {
                        try {
                            String sha = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(r.body()));
                            if (sha.equals(sha1)) resultado(server, true, "correcto ✔ (es el paquete de esta versión)");
                            else resultado(server, false, "el .zip del enlace NO es el de esta versión. Sube "
                                    + "config/pastaland-mate/PastaLand-Mate.zip del servidor y pon el enlace nuevo.");
                        } catch (NoSuchAlgorithmException e) {
                            resultado(server, false, "no se pudo comprobar.");
                        }
                    }
                });
    }

    private static void resultado(MinecraftServer server, boolean ok, String texto) {
        verificacion = texto;
        verificacionOk = ok;
        if (ok) PastaLandMate.LOGGER.info("Paquete del mate: {}", texto);
        else PastaLandMate.LOGGER.warn("Paquete del mate: {}", texto);
        server.execute(() -> {
            MutableComponent msg = Component.literal("[Mate] ").withStyle(ChatFormatting.GREEN)
                    .append(Component.literal("Paquete del mate: " + texto).withStyle(ok ? ChatFormatting.GREEN : ChatFormatting.RED));
            for (ServerPlayer j : server.getPlayerList().getPlayers()) {
                if (server.getPlayerList().isOp(j.nameAndId())) j.sendSystemMessage(msg);
            }
        });
    }
}
