package net.pastaland.eventos.krampus;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/**
 * Un muñeco de nieve del jardín que solo se mueve cuando nadie lo mira. Cada vez que le das la espalda está un poco
 * más cerca; si llega a tu lado, susto, y vuelve a su sitio como si nada. Nunca entra en la casa.
 */
final class Muneco {

    private Muneco() {
    }

    private static final Vec3 ORIGEN = new Vec3(-9.5, 65, -13.5);
    /** No pasa del porche (z = -5) ni se aleja de la casa. */
    private static final double Z_MAX = -5.5;

    private static final List<Display.BlockDisplay> PARTES = new ArrayList<>();
    private static Vec3 pos;
    private static float yaw;
    private static int espera;

    static void crear(ServerLevel l) {
        quitar();
        pos = ORIGEN;
        yaw = 0;
        PARTES.add(Piezas.bloque(l, pos, Blocks.SNOW_BLOCK.defaultBlockState(), new Vector3f(), 1F, false));
        PARTES.add(Piezas.bloque(l, pos, Blocks.SNOW_BLOCK.defaultBlockState(), new Vector3f(), 0.75F, false));
        PARTES.add(Piezas.bloque(l, pos, Blocks.CARVED_PUMPKIN.defaultBlockState(), new Vector3f(), 0.6F, false));
        for (Display.BlockDisplay d : PARTES) {
            d.setViewRange(2F);
            Piezas.anadir(l, d);
        }
        colocar(0);
    }

    private static void colocar(int interp) {
        float[] y = {0.5F, 1.35F, 2.0F};
        float[] tam = {1F, 0.75F, 0.6F};
        for (int i = 0; i < PARTES.size(); i++) {
            Display.BlockDisplay d = PARTES.get(i);
            if (interp > 0) {
                d.setPosRotInterpolationDuration(interp);
            }
            d.snapTo(pos.x, pos.y, pos.z, 0, 0);
            d.setTransformation(new Transformation(new Matrix4f().translate(0, y[i], 0)
                    .rotate(new Quaternionf().rotateY((180F - yaw) * Mth.DEG_TO_RAD)).scale(tam[i]).translate(-0.5F, -0.5F, -0.5F)));
        }
    }

    static void tick(ServerLevel l, int t) {
        if (PARTES.isEmpty()) {
            if (t % 20 == 0 && !l.players().isEmpty()) crear(l);
            return;
        }
        if (t % 10 != 0) return;
        if (espera > 0) {
            espera--;
            return;
        }
        ServerPlayer cerca = null;
        double mejor = 22 * 22;
        for (ServerPlayer j : l.players()) {
            if (j.isSpectator()) continue;
            double d = j.position().distanceToSqr(pos);
            if (d < mejor) {
                mejor = d;
                cerca = j;
            }
        }
        if (cerca == null) return;
        // ¿Alguien lo está mirando? (de frente y a menos de 30 bloques)
        Vec3 centro = pos.add(0, 1.2, 0);
        for (ServerPlayer j : l.players()) {
            if (j.isSpectator()) continue;
            Vec3 a = centro.subtract(j.getEyePosition());
            if (a.lengthSqr() > 30 * 30) continue;
            if (j.getLookAngle().dot(a.normalize()) > 0.55) return;
        }
        Vec3 meta = cerca.position();
        if (meta.z > Z_MAX + 2) return; // dentro de la casa o en el porche: ahí no entra
        Vec3 d = meta.subtract(pos);
        double dist = Math.sqrt(d.x * d.x + d.z * d.z);
        if (dist < 2.2) {
            asustar(l, cerca);
            return;
        }
        double paso = Math.min(1.6, dist - 1.5);
        Vec3 nueva = new Vec3(pos.x + d.x / dist * paso, pos.y, pos.z + d.z / dist * paso);
        if (nueva.z > Z_MAX) nueva = new Vec3(nueva.x, nueva.y, Z_MAX);
        // Que apoye en el suelo y no se meta en un bloque.
        BlockPos b = BlockPos.containing(nueva);
        for (int k = 0; k < 3 && !l.getBlockState(b).getCollisionShape(l, b).isEmpty(); k++) b = b.above();
        for (int k = 0; k < 3 && l.getBlockState(b.below()).getCollisionShape(l, b.below()).isEmpty(); k++) b = b.below();
        if (!l.getBlockState(b).getCollisionShape(l, b).isEmpty()) return;
        pos = new Vec3(nueva.x, b.getY(), nueva.z);
        yaw = (float) (Mth.atan2(d.z, d.x) * Mth.RAD_TO_DEG) - 90F;
        colocar(3);
        l.playSound(null, BlockPos.containing(pos), SoundEvents.SNOW_STEP, SoundSource.HOSTILE, 0.8F, 0.6F);
        espera = 2 + l.getRandom().nextInt(3);
    }

    private static void asustar(ServerLevel l, ServerPlayer j) {
        l.playSound(null, j.blockPosition(), SoundEvents.SNOW_GOLEM_HURT, SoundSource.HOSTILE, 2F, 0.4F);
        Sonidos.para(j, Sonidos.SUSURRO, SoundSource.HOSTILE, 1.5F, 0.6F);
        j.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 60, 0, false, false));
        j.displayClientMessage(Component.literal("☃ …¿quién te dejó solo con él?").withStyle(ChatFormatting.AQUA, ChatFormatting.ITALIC), true);
        l.sendParticles(ParticleTypes.SNOWFLAKE, pos.x, pos.y + 1.2, pos.z, 50, 0.4, 0.8, 0.4, 0.08);
        // Vuelve a su sitio.
        pos = ORIGEN;
        yaw = 0;
        colocar(0);
        espera = 30;
    }

    static void quitar() {
        PARTES.forEach(Piezas::quitar);
        PARTES.clear();
        espera = 0;
    }
}
