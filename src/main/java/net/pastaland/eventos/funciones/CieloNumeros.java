package net.pastaland.eventos.funciones;

import com.mojang.math.Transformation;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Brightness;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Texto gigante y luminoso en el cielo, delante de cada jugador (cuenta atrás y año nuevo de Nochevieja).
 * Cada jugador tiene su propio cartel, que se reutiliza y desaparece solo a los pocos segundos.
 */
public final class CieloNumeros {

    private static final float ESCALA = 44F;
    private static final int VIDA = 30;

    private record Cartel(Display.TextDisplay texto, int[] vida) {
    }

    private static final Map<UUID, Cartel> CARTELES = new HashMap<>();

    private CieloNumeros() {
    }

    /** Muestra (o actualiza) el texto en el cielo delante del jugador. */
    public static void dibujar(ServerPlayer jugador, String texto, int color) {
        if (!(jugador.level() instanceof ServerLevel level)) return;
        float yaw = jugador.getYRot() * Mth.DEG_TO_RAD;
        Vec3 delante = new Vec3(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 pos = jugador.position().add(delante.scale(48)).add(0, 12, 0);
        Component c = Component.literal(texto).withStyle(s -> s.withColor(TextColor.fromRgb(color)).withBold(true));

        Cartel cartel = CARTELES.get(jugador.getUUID());
        if (cartel == null || cartel.texto().isRemoved() || cartel.texto().level() != level) {
            Display.TextDisplay d = Piezas.texto(level, pos, c);
            d.setBackgroundColor(0);
            d.setBrightnessOverride(new Brightness(15, 15));
            d.setViewRange(4F);
            d.setTransformation(new Transformation(new Vector3f(), new Quaternionf(), new Vector3f(ESCALA), new Quaternionf()));
            d.setPosRotInterpolationDuration(3);
            Piezas.anadir(level, d);
            cartel = new Cartel(d, new int[]{VIDA});
            CARTELES.put(jugador.getUUID(), cartel);
        } else {
            cartel.texto().setText(c);
            cartel.texto().snapTo(pos.x, pos.y, pos.z);
            cartel.vida()[0] = VIDA;
        }
    }

    /** Quita los carteles que llevan un rato sin actualizarse. */
    public static void alTick(MinecraftServer server) {
        for (Iterator<Map.Entry<UUID, Cartel>> it = CARTELES.entrySet().iterator(); it.hasNext(); ) {
            Cartel c = it.next().getValue();
            if (--c.vida()[0] <= 0 || c.texto().isRemoved()) {
                Piezas.quitar(c.texto());
                it.remove();
            }
        }
    }
}
