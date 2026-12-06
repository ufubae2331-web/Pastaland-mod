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
 *   <li>{@link KrampusPose} / {@link KrampusFin}: el Krampus en 3D (lo dibuja el cliente con su modelo).</li>
 *   <li>{@link Efecto}: efectos de pantalla (escarcha del congelado, fundido del portal, niebla de la
 *   guarida...) con una intensidad y una duración.</li>
 * </ul>
 */
public final class Paquetes {

    private Paquetes() {
    }

    /**
     * Pose de un Krampus. {@code modelo}: id del modelo en el servidor. {@code entidad}: mob o soporte al que va pegado
     * (-1 = quieto en x, y, z). {@code yaw}: NaN = usar el giro del cuerpo del mob. {@code interp}: ticks para llegar a
     * esta pose. {@code ojos}: 0 normales, si no 0x1RRGGBB. {@code oculto}: bit por hueso. {@code datos}: por hueso
     * giro y desplazamiento (6 floats), y al final raíz (3), giro de la raíz (3) y tamaño.
     */
    public record KrampusPose(int modelo, int entidad, double x, double y, double z, float yaw, float escala, int interp,
                              int ojos, boolean furia, int oculto, float[] datos) implements CustomPacketPayload {
        public static final Type<KrampusPose> TYPE = new Type<>(Red.id("krampus_pose"));
        public static final StreamCodec<FriendlyByteBuf, KrampusPose> CODEC = StreamCodec.ofMember(KrampusPose::escribir, KrampusPose::leer);

        private void escribir(FriendlyByteBuf b) {
            b.writeVarInt(modelo);
            b.writeVarInt(entidad);
            b.writeDouble(x);
            b.writeDouble(y);
            b.writeDouble(z);
            b.writeFloat(yaw);
            b.writeFloat(escala);
            b.writeVarInt(interp);
            b.writeInt(ojos);
            b.writeBoolean(furia);
            b.writeInt(oculto);
            b.writeVarInt(datos.length);
            for (float f : datos) b.writeFloat(f);
        }

        private static KrampusPose leer(FriendlyByteBuf b) {
            int modelo = b.readVarInt(), entidad = b.readVarInt();
            double x = b.readDouble(), y = b.readDouble(), z = b.readDouble();
            float yaw = b.readFloat(), escala = b.readFloat();
            int interp = b.readVarInt(), ojos = b.readInt();
            boolean furia = b.readBoolean();
            int oculto = b.readInt();
            int n = b.readVarInt();
            if (n < 0 || n > 1024) throw new IllegalArgumentException("Pose del Krampus con " + n + " datos");
            float[] datos = new float[n];
            for (int i = 0; i < n; i++) datos[i] = b.readFloat();
            return new KrampusPose(modelo, entidad, x, y, z, yaw, escala, interp, ojos, furia, oculto, datos);
        }

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Ese Krampus ya no está. */
    public record KrampusFin(int modelo) implements CustomPacketPayload {
        public static final Type<KrampusFin> TYPE = new Type<>(Red.id("krampus_fin"));
        public static final StreamCodec<FriendlyByteBuf, KrampusFin> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, KrampusFin::modelo, KrampusFin::new);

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
        PayloadTypeRegistry.playS2C().register(KrampusPose.TYPE, KrampusPose.CODEC);
        PayloadTypeRegistry.playS2C().register(KrampusFin.TYPE, KrampusFin.CODEC);
        // Al cambiar de dimensión, lo mismo que al entrar (el cliente borra lo del mundo anterior).
        net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((j, desde, hacia) -> {
            if (Red.tieneMod(j)) alEntrar.accept(j);
        });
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
