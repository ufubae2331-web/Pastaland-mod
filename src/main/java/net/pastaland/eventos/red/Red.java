package net.pastaland.eventos.red;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.config.ConfigEvento;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Canal entre el servidor y el mod del cliente. Al entrar:
 * <ol>
 *   <li>Si el cliente no tiene el mod (no escucha nuestro canal), se lo saca con un mensaje de dónde bajarlo.</li>
 *   <li>Si lo tiene, el servidor le manda su versión ({@link Hola}); el cliente contesta con la suya
 *   ({@link Version}). Si no coinciden, se lo saca diciendo cuál tiene y cuál hace falta.</li>
 * </ol>
 * Los nombres de {@link ConfigEvento#sinModPermitidos} entran igual (bots de prueba).
 */
public final class Red {

    private Red() {
    }

    public static Identifier id(String ruta) {
        return Identifier.fromNamespaceAndPath(PastaLandEventos.MOD_ID, ruta);
    }

    /** Servidor → cliente: versión del servidor. */
    public record Hola(String version) implements CustomPacketPayload {
        public static final Type<Hola> TYPE = new Type<>(id("hola"));
        public static final StreamCodec<FriendlyByteBuf, Hola> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Hola::version, Hola::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Cliente → servidor: versión del mod que tiene instalado. */
    public record Version(String version) implements CustomPacketPayload {
        public static final Type<Version> TYPE = new Type<>(id("version"));
        public static final StreamCodec<FriendlyByteBuf, Version> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Version::version, Version::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Jugadores que ya confirmaron el mod (versión correcta). */
    private static final Map<UUID, String> CON_MOD = new HashMap<>();

    public static String version() {
        return FabricLoader.getInstance().getModContainer(PastaLandEventos.MOD_ID)
                .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("?");
    }

    public static void registrar() {
        PayloadTypeRegistry.playS2C().register(Hola.TYPE, Hola.CODEC);
        // También en la etapa de conexión: así se rechaza a quien no tiene el mod antes de que entre al mundo.
        PayloadTypeRegistry.configurationS2C().register(Hola.TYPE, Hola.CODEC);
        net.fabricmc.fabric.api.networking.v1.ServerConfigurationConnectionEvents.CONFIGURE.register((handler, server) -> {
            if (net.fabricmc.fabric.api.networking.v1.ServerConfigurationNetworking.canSend(handler, Hola.TYPE)) return;
            ConfigEvento c = PastaLandEventos.config();
            String nombre = handler.getOwner().name();
            if (!c.exigirModCliente || permitido(nombre)) return;
            PastaLandEventos.LOGGER.info("[Mod cliente] {} intentó entrar sin el mod", nombre);
            handler.disconnect(mensajeSinMod());
        });
        PayloadTypeRegistry.playC2S().register(Version.TYPE, Version.CODEC);
        Paquetes.registrar();
        ServerPlayNetworking.registerGlobalReceiver(Version.TYPE, (p, ctx) -> {
            ServerPlayer j = ctx.player();
            String suya = p.version(), nuestra = version();
            if (!suya.equals(nuestra) && PastaLandEventos.config().exigirModCliente && !permitido(j.getGameProfile().name())) {
                PastaLandEventos.LOGGER.info("[Mod cliente] {} tiene la versión {} (el servidor usa {})", j.getGameProfile().name(), suya, nuestra);
                j.connection.disconnect(Component.literal("PastaLand: tenés la versión " + suya + " del mod PastaLand Eventos y el servidor usa la " + nuestra + ".\n")
                        .append(enlace()));
                return;
            }
            CON_MOD.put(j.getUUID(), suya);
            Paquetes.alConfirmar(j);
        });
    }

    /** Al entrar: ¿tiene el mod? */
    public static void alConectar(ServerGamePacketListenerImpl handler, MinecraftServer server) {
        ServerPlayer j = handler.player;
        CON_MOD.remove(j.getUUID());
        if (ServerPlayNetworking.canSend(handler, Hola.TYPE)) {
            ServerPlayNetworking.send(j, new Hola(version()));
            return;
        }
        ConfigEvento c = PastaLandEventos.config();
        if (!c.exigirModCliente || permitido(j.getGameProfile().name())) return;
        PastaLandEventos.LOGGER.info("[Mod cliente] {} intentó entrar sin el mod", j.getGameProfile().name());
        handler.disconnect(mensajeSinMod());
    }

    private static Component mensajeSinMod() {
        return Component.literal("PastaLand: para jugar hace falta instalar el mod PastaLand Eventos " + version()
                + " (con Fabric Loader y Fabric API).\n").withStyle(ChatFormatting.GOLD).append(enlace());
    }

    public static void alDesconectar(ServerPlayer j) {
        CON_MOD.remove(j.getUUID());
    }

    /** True si este jugador tiene el mod (y la versión del servidor). */
    public static boolean tieneMod(ServerPlayer j) {
        return CON_MOD.containsKey(j.getUUID());
    }

    private static Component enlace() {
        String e = PastaLandEventos.config().enlaceModCliente;
        return Component.literal(e.isEmpty() ? "Pedile el paquete a un administrador del servidor." : "Bajalo de: " + e).withStyle(ChatFormatting.AQUA);
    }

    private static boolean permitido(String nombre) {
        for (String p : PastaLandEventos.config().sinModPermitidos) {
            if (p.endsWith("*") ? nombre.startsWith(p.substring(0, p.length() - 1)) : nombre.equalsIgnoreCase(p)) return true;
        }
        return false;
    }
}
