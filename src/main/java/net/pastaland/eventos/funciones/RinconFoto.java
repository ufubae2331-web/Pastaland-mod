package net.pastaland.eventos.funciones;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.datos.DatosEvento;
import net.pastaland.eventos.evento.GestorEvento;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Rincón de la foto de Navidad: un fondo decorado (pared nevada, guirnalda, dos abetos, regalos y un cartel)
 * para sacar la foto de grupo con Camerapture. Lo coloca un OP mirando hacia donde quiere el fondo.
 */
public final class RinconFoto {

    private static final List<Display> PARTES = new ArrayList<>();

    private RinconFoto() {
    }

    public static String colocar(ServerPlayer op) {
        if (!op.level().dimension().equals(net.minecraft.world.level.Level.OVERWORLD)) return "El rincón tiene que estar en el Overworld.";
        BlockPos p = op.blockPosition();
        DatosEvento d = DatosEvento.get();
        d.foto = new DatosEvento.Posicion("minecraft:overworld", p.getX(), p.getY(), p.getZ());
        // Se redondea a la dirección cardinal más cercana para que el fondo quede recto.
        d.fotoGiro = Math.round(op.getYRot() / 90F) * 90F;
        DatosEvento.marcar();
        quitarPartes();
        return null;
    }

    public static void quitar() {
        DatosEvento.get().foto = null;
        DatosEvento.marcar();
        quitarPartes();
    }

    public static void alTick(MinecraftServer server, int tick) {
        if (tick % 20 != 0) return;
        DatosEvento.Posicion p = DatosEvento.get().foto;
        if (!GestorEvento.activo() || p == null) {
            quitarPartes();
            return;
        }
        ServerLevel level = server.overworld();
        boolean cerca = Lugares.jugadorCerca(level, p.x() + 0.5, p.z() + 0.5, 48) != null;
        if (cerca && PARTES.isEmpty() && level.isLoaded(new BlockPos(p.x(), p.y(), p.z()))) construir(level, p, DatosEvento.get().fotoGiro);
        else if (!cerca && !PARTES.isEmpty()) quitarPartes();
    }

    private static void construir(ServerLevel level, DatosEvento.Posicion p, float giro) {
        float yaw = giro * Mth.DEG_TO_RAD;
        Vector3f delante = new Vector3f(-Mth.sin(yaw), 0, Mth.cos(yaw));
        Vector3f derecha = new Vector3f(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        Quaternionf q = new Quaternionf().rotationY(-yaw);
        // El fondo va 3 bloques por delante de donde estaba el OP.
        Vec3 base = new Vec3(p.x() + 0.5 + delante.x * 3, p.y(), p.z() + 0.5 + delante.z * 3);

        // Pared nevada con marco de abeto.
        parte(level, base, Blocks.SNOW_BLOCK.defaultBlockState(), derecha, delante, 0F, 2F, 0.2F, new Vector3f(7F, 4F, 0.15F), q, false);
        for (float r : new float[]{-3.6F, 3.6F}) {
            parte(level, base, Blocks.SPRUCE_LOG.defaultBlockState(), derecha, delante, r, 2F, 0.2F, new Vector3f(0.3F, 4.2F, 0.3F), q, false);
        }
        parte(level, base, Blocks.SPRUCE_LOG.defaultBlockState(), derecha, delante, 0F, 4.1F, 0.2F, new Vector3f(7.5F, 0.3F, 0.3F), q, false);
        // Guirnalda de bolas rojas, verdes y doradas que brillan.
        BlockState[] bolas = {Blocks.RED_CONCRETE.defaultBlockState(), Blocks.LIME_CONCRETE.defaultBlockState(), Blocks.GOLD_BLOCK.defaultBlockState()};
        for (int i = 0; i < 13; i++) {
            float r = -3.0F + i * 0.5F;
            float y = 3.65F - 0.25F * (float) Math.sin(i * Math.PI / 6);
            parte(level, base, bolas[i % 3], derecha, delante, r, y, 0.05F, new Vector3f(0.22F), q, true);
        }
        // Dos abetos a los lados, con estrella.
        for (float r : new float[]{-2.8F, 2.8F}) {
            for (int n = 0; n < 4; n++) {
                float tam = 1.5F - n * 0.35F;
                parte(level, base, Blocks.SPRUCE_LEAVES.defaultBlockState(), derecha, delante, r, 0.3F + n * 0.55F, -0.6F,
                        new Vector3f(tam, 0.55F, tam), q, false);
            }
            parte(level, base, Blocks.GLOWSTONE.defaultBlockState(), derecha, delante, r, 2.6F, -0.6F, new Vector3f(0.3F),
                    new Quaternionf(q).rotateZ((float) Math.PI / 4), true);
        }
        // Regalos al pie de la pared.
        BlockState[] cajas = {Blocks.RED_CONCRETE.defaultBlockState(), Blocks.BLUE_CONCRETE.defaultBlockState(),
                Blocks.GREEN_CONCRETE.defaultBlockState(), Blocks.PURPLE_CONCRETE.defaultBlockState()};
        float[] sitios = {-1.6F, -0.9F, 0.9F, 1.7F};
        for (int i = 0; i < 4; i++) {
            float t = 0.45F + (i % 2) * 0.15F;
            parte(level, base, cajas[i], derecha, delante, sitios[i], t / 2, -0.5F, new Vector3f(t), q, false);
            parte(level, base, Blocks.GOLD_BLOCK.defaultBlockState(), derecha, delante, sitios[i], t / 2, -0.5F,
                    new Vector3f(t + 0.02F, t + 0.02F, 0.08F), q, false);
        }
        // Cartel grande sobre la pared y otro pequeño donde se pone la gente.
        int ano = Resumen.anoEvento();
        Display.TextDisplay titulo = Piezas.texto(level, base.add(0, 4.7, 0), Component.literal("🎄 Feliz Navidad 🎄\n")
                .withStyle(ChatFormatting.RED, ChatFormatting.BOLD).append(Component.literal("PastaLand " + ano).withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD)));
        titulo.setBillboardConstraints(Display.BillboardConstraints.VERTICAL);
        titulo.setTransformation(new com.mojang.math.Transformation(null, null, new Vector3f(2.2F), null));
        titulo.setBackgroundColor(0xC0FFFFFF);
        titulo.setViewRange(1.2F);
        PARTES.add(titulo);
        Display.TextDisplay aviso = Piezas.texto(level, new Vec3(p.x() + 0.5, p.y() + 0.4, p.z() + 0.5),
                Component.literal("📸 Rincón de la foto\n").withStyle(ChatFormatting.GOLD)
                        .append(Component.literal("Poneos delante del fondo y ¡sonreíd!").withStyle(ChatFormatting.WHITE)));
        PARTES.add(aviso);
        for (Display d : PARTES) Piezas.anadir(level, d);
    }

    private static void parte(ServerLevel level, Vec3 base, BlockState b, Vector3f derecha, Vector3f delante, float r, float y, float f,
                              Vector3f tam, Quaternionf q, boolean brilla) {
        Vector3f off = new Vector3f(derecha).mul(r).add(0, y, 0).add(new Vector3f(delante).mul(f));
        PARTES.add(Piezas.bloque(level, base, b, off, tam, q, brilla));
    }

    private static void quitarPartes() {
        PARTES.forEach(Piezas::quitar);
        PARTES.clear();
    }
}
