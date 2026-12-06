package net.pastaland.eventos.red;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.function.Consumer;

/**
 * Lo que el servidor le cuenta al mod del cliente para que dibuje cosas que Minecraft solo no puede.
 * <ul>
 *   <li>{@link Krampus}: qué entidad es el Krampus, qué animación hace desde cuándo y si está en furia.
 *   El cliente la dibuja con su modelo animado en lugar del mob que la lleva.</li>
 *   <li>{@link Efecto}: efectos de pantalla (escarcha del congelado, fundido del portal, niebla de la
 *   guarida...) con una intensidad y una duración.</li>
 * </ul>
 */
public final class Paquetes {

    private Paquetes() {
    }

    /** Estado del Krampus. {@code entidad} = -1: ya no hay Krampus. {@code desde} = tick del servidor. */
    public record Krampus(int entidad, String animacion, long desde, boolean furia, float escala) implements CustomPacketPayload {
        public static final Type<Krampus> TYPE = new Type<>(Red.id("krampus"));
        public static final StreamCodec<FriendlyByteBuf, Krampus> CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Krampus::entidad,
                ByteBufCodecs.STRING_UTF8, Krampus::animacion,
                ByteBufCodecs.VAR_LONG, Krampus::desde,
                ByteBufCodecs.BOOL, Krampus::furia,
                ByteBufCodecs.FLOAT, Krampus::escala,
                Krampus::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Efecto de pantalla o de ambiente: {@code tipo} (escarcha, fundido, guarida...), intensidad 0..1 y ticks (0 = hasta nuevo aviso). */
    public record Efecto(String tipo, float valor, int ticks) implements CustomPacketPayload {
        public static final Type<Efecto> TYPE = new Type<>(Red.id("efecto"));
        public static final StreamCodec<FriendlyByteBuf, Efecto> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, Efecto::tipo,
                ByteBufCodecs.FLOAT, Efecto::valor,
                ByteBufCodecs.VAR_INT, Efecto::ticks,
                Efecto::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Lo que hay que mandarle a alguien que acaba de confirmar que tiene el mod (estado actual). */
    private static Consumer<ServerPlayer> alEntrar = j -> {
    };

    static void registrar() {
        PayloadTypeRegistry.playS2C().register(Krampus.TYPE, Krampus.CODEC);
        PayloadTypeRegistry.playS2C().register(Efecto.TYPE, Efecto.CODEC);
    }

    /** Para que un sistema le mande su estado a quien entra (p. ej. el Krampus que ya está peleando). */
    public static void alEntrar(Consumer<ServerPlayer> c) {
        alEntrar = alEntrar.andThen(c);
    }

    static void alConfirmar(ServerPlayer j) {
        alEntrar.accept(j);
    }

    public static void enviar(ServerPlayer j, CustomPacketPayload p) {
        if (ServerPlayNetworking.canSend(j, p.type())) ServerPlayNetworking.send(j, p);
    }

    public static void enviar(ServerLevel l, CustomPacketPayload p) {
        for (ServerPlayer j : l.players()) enviar(j, p);
    }

    public static void efecto(ServerPlayer j, String tipo, float valor, int ticks) {
        enviar(j, new Efecto(tipo, valor, ticks));
    }
}
