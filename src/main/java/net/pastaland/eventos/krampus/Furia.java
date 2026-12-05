package net.pastaland.eventos.krampus;

import com.mojang.math.Transformation;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Display;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.pastaland.eventos.funciones.Piezas;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * La furia final cambia la arena: el Krampus revienta su propio altar (el ventanal rojo y las calaveras saltan en
 * pedazos) y, poco después, su trineo cae ardiendo del cielo y se estrella en el centro. Los restos arden: quien se
 * queda encima se quema. Todo lo roto se guarda y se repone al terminar la pesadilla.
 */
final class Furia {

    private Furia() {
    }

    private static final int CAIDA = 40;
    /** Dónde se estrella (un poco al norte del centro, para que no caiga encima de quien esté en medio). */
    private static final Vec3 IMPACTO = new Vec3(0.5, Escenarios.SUELO + 1, -6.5);
    private static final double RADIO_FUEGO = 3.2;

    private static final Map<BlockPos, BlockState> ROTOS = new LinkedHashMap<>();
    private static Display.ItemDisplay trineo;
    private static int desde = -1;

    /** Empieza la furia (vida = tick del jefe). */
    static void empezar(ServerLevel l, int vida) {
        romperAltar(l);
        desde = vida;
    }

    private static void romperAltar(ServerLevel l) {
        int y = Escenarios.SUELO + 4;
        for (int x = -3; x <= 3; x++) {
            for (int yy = y + 4; yy <= y + 10; yy++) romper(l, new BlockPos(x, yy, -37), Blocks.RED_STAINED_GLASS);
        }
        romper(l, new BlockPos(0, y + 7, -34), Blocks.WITHER_SKELETON_SKULL);
        romper(l, new BlockPos(0, y + 16, -37), Blocks.WITHER_SKELETON_SKULL);
        Vec3 c = new Vec3(0.5, y + 7, -36.5);
        l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.x, c.y, c.z, 1, 0, 0, 0, 0);
        l.sendParticles(ParticleTypes.LAVA, c.x, c.y, c.z, 40, 3, 3, 0.5, 0);
        l.playSound(null, BlockPos.containing(c), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 4F, 0.5F);
        l.playSound(null, BlockPos.containing(c), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 3F, 0.7F);
    }

    private static void romper(ServerLevel l, BlockPos p, Block esperado) {
        BlockState s = l.getBlockState(p);
        if (!s.is(esperado)) return;
        ROTOS.putIfAbsent(p, s);
        l.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.2);
    }

    /** Cada tick de la furia. */
    static void tick(ServerLevel l, int vida) {
        if (desde < 0) return;
        int k = vida - desde;
        if (k == 60) {
            // Primero se oye y se ve una estela en el cielo.
            l.playSound(null, BlockPos.containing(IMPACTO), SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 5F, 0.4F);
            for (ServerPlayer j : l.players()) {
                j.displayClientMessage(Component.literal("🔥 ¡Mirá arriba! ¡El trineo del Krampus se viene abajo!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD), true);
            }
            Quaternionf giro = new Quaternionf().rotateY((float) Math.PI).rotateX(0.5F);
            trineo = Piezas.modelo(l, IMPACTO, "trineo", new Vector3f(0, 1, 0), giro, 3F, true);
            // Sale de lo alto, detrás del altar, y el cliente lo interpola hasta el suelo.
            trineo.setTransformation(new Transformation(new Matrix4f().translate(0, 30, -30).rotate(giro).scale(3F)));
            trineo.setViewRange(4F);
            Piezas.anadir(l, trineo);
        }
        if (k == 63 && trineo != null) {
            Quaternionf giro = new Quaternionf().rotateY((float) Math.PI).rotateZ(0.35F).rotateX(-0.2F);
            trineo.setTransformation(new Transformation(new Matrix4f().translate(0, 0.9F, 0).rotate(giro).scale(3F)));
            trineo.setTransformationInterpolationDuration(CAIDA);
            trineo.setTransformationInterpolationDelay(0);
        }
        if (k > 60 && k < 63 + CAIDA) {
            // Estela de fuego aproximada (sigue la misma recta que el modelo).
            float f = (k - 63) / (float) CAIDA;
            Vec3 p = IMPACTO.add(0, 30 * (1 - Math.max(0, f)), -30 * (1 - Math.max(0, f)));
            l.sendParticles(ParticleTypes.FLAME, p.x, p.y + 1, p.z, 12, 1, 0.6, 1, 0.02);
            l.sendParticles(ParticleTypes.LARGE_SMOKE, p.x, p.y + 1.5, p.z, 6, 1, 0.6, 1, 0.01);
        }
        if (k == 63 + CAIDA) {
            Vec3 p = IMPACTO;
            l.explode(null, p.x, p.y, p.z, 3F, Level.ExplosionInteraction.NONE);
            l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, p.x, p.y + 1, p.z, 2, 1, 0.5, 1, 0);
            l.sendParticles(ParticleTypes.LAVA, p.x, p.y + 1, p.z, 60, 2.5, 1, 2.5, 0);
            l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.SPRUCE_PLANKS.defaultBlockState()), p.x, p.y + 1, p.z, 150, 2, 1, 2, 0.4);
            l.playSound(null, BlockPos.containing(p), SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 5F, 0.6F);
            l.playSound(null, BlockPos.containing(p), Sonidos.CASCABEL, SoundSource.HOSTILE, 3F, 0.6F);
        }
        if (k > 63 + CAIDA) {
            // Los restos arden.
            if (vida % 3 == 0) {
                l.sendParticles(ParticleTypes.FLAME, IMPACTO.x, IMPACTO.y + 0.4, IMPACTO.z, 10, 1.6, 0.4, 1.6, 0.02);
                l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, IMPACTO.x, IMPACTO.y + 1.2, IMPACTO.z, 1, 1, 0.3, 1, 0.03);
            }
            if (vida % 40 == 0) l.playSound(null, BlockPos.containing(IMPACTO), SoundEvents.FIRE_AMBIENT, SoundSource.HOSTILE, 2F, 0.8F);
            if (vida % 10 == 0) {
                for (ServerPlayer j : l.players()) {
                    if (j.isSpectator() || j.isCreative() || Pesadilla.congelado(j)) continue;
                    double dx = j.getX() - IMPACTO.x, dz = j.getZ() - IMPACTO.z;
                    if (dx * dx + dz * dz > RADIO_FUEGO * RADIO_FUEGO || j.getY() > IMPACTO.y + 3) continue;
                    j.igniteForSeconds(3);
                    j.hurtServer(l, l.damageSources().inFire(), 2F);
                    j.displayClientMessage(Component.literal("🔥 ¡Los restos del trineo queman!").withStyle(ChatFormatting.GOLD), true);
                }
            }
        }
    }

    /** Quita el trineo (al morir o irse el Krampus). */
    static void quitarTrineo() {
        if (trineo != null) Piezas.quitar(trineo);
        trineo = null;
        desde = -1;
    }

    /** Repone el altar roto (al terminar la pesadilla o apagarse el servidor). */
    static void restaurar(MinecraftServer srv) {
        quitarTrineo();
        if (ROTOS.isEmpty() || srv == null) return;
        ServerLevel l = srv.getLevel(Pesadilla.GUARIDA);
        if (l == null) return;
        for (Map.Entry<BlockPos, BlockState> e : ROTOS.entrySet()) {
            l.setBlock(e.getKey(), e.getValue(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        ROTOS.clear();
    }
}
