package net.pastaland.eventos.evento;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundResourcePackPopPacket;
import net.minecraft.network.protocol.common.ClientboundResourcePackPushPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.config.ConfigEvento;

import java.io.IOException;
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
    private static final UUID ID = UUID.nameUUIDFromBytes("pastaland:navidad".getBytes());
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

    public static boolean configurado() {
        ConfigEvento config = PastaLandEventos.config();
        return config.papaNoelActivo && !config.paqueteUrl.isEmpty();
    }

    public static void enviar(ServerPlayer jugador) {
        if (!configurado()) {
            return;
        }
        ConfigEvento config = PastaLandEventos.config();
        Component aviso = Component.literal("PastaLand · Navidad\n").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)
                .append(Component.literal("Acepta este paquete para ver a Papá Noel con su traje. Se quita solo al terminar el evento.")
                        .withStyle(ChatFormatting.WHITE));
        jugador.connection.send(new ClientboundResourcePackPushPacket(ID, config.paqueteUrl, sha1(), config.paqueteObligatorio, Optional.of(aviso)));
    }

    public static void enviarATodos(MinecraftServer server) {
        server.getPlayerList().getPlayers().forEach(PaqueteRecursos::enviar);
    }

    public static void retirarATodos(MinecraftServer server) {
        for (ServerPlayer jugador : server.getPlayerList().getPlayers()) {
            jugador.connection.send(new ClientboundResourcePackPopPacket(Optional.of(ID)));
        }
    }
}
