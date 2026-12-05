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
 * Campanas enjauladas: las del sótano y lo alto de la torre están dentro de una jaula que solo se levanta mientras
 * alguien pisa una placa en el piso de abajo/arriba (cosa de dos). Si se juega solo, aguantar cinco segundos en la
 * placa la deja abierta un rato para llegar corriendo.
 */
final class Jaulas {

    private Jaulas() {
    }

    private static final int SOLO_PISAR = 100;
    private static final int SOLO_ABIERTA = 500;

    private static final class Jaula {
        final Vec3 campana, placa;
        final List<Display.BlockDisplay> barrotes = new ArrayList<>();
        final List<net.minecraft.world.entity.Entity> piezas = new ArrayList<>();
        Display.TextDisplay letrero;
        boolean abierta, libre;
        int pisada, abiertaHasta = -1;

        Jaula(Vec3 campana, Vec3 placa) {
            this.campana = campana;
            this.placa = placa;
        }
    }

    private static final List<Jaula> JAULAS = new ArrayList<>();

    /** Enjaula las campanas que lo merecen (sótano: y &lt; 64; lo alto de la torre: y &gt; 80). */
    static void crear(ServerLevel l, List<Vec3> campanas) {
        quitar();
        for (Vec3 c : campanas) {
            if (c.y >= 64 && c.y <= 80) continue;
            // Sótano: la placa está arriba, en la cocina. Torre: abajo, en la planta baja de la torre.
            Vec3 placa = sitioLibre(l, c.y < 64 ? new Vec3(4.5, 66, 8.5) : new Vec3(10.5, 66, 0.5));
            Jaula j = new Jaula(c, placa);
            var panel = Blocks.IRON_BARS.defaultBlockState().setValue(net.minecraft.world.level.block.IronBarsBlock.EAST, true)
                    .setValue(net.minecraft.world.level.block.IronBarsBlock.WEST, true);
            for (int k = 0; k < 5; k++) {
                Display.BlockDisplay b = Piezas.bloque(l, c, k < 4 ? panel : Blocks.IRON_TRAPDOOR.defaultBlockState(), new Vector3f(), 0.9F, false);
                b.setTransformation(matriz(k, false));
                Piezas.anadir(l, b);
                j.barrotes.add(b);
            }
            Display.BlockDisplay p = Piezas.bloque(l, placa, Blocks.HEAVY_WEIGHTED_PRESSURE_PLATE.defaultBlockState(), new Vector3f(0, 0.5F, 0), 1F, false);
            Piezas.anadir(l, p);
            j.piezas.add(p);
            Display.TextDisplay t = Piezas.texto(l, placa.add(0, 1.3, 0), Component.literal("⚙ Pisá aquí para abrir la jaula\n" + (c.y < 64 ? "del sótano" : "de lo alto de la torre"))
                    .withStyle(ChatFormatting.GOLD));
            t.setViewRange(0.25F);
            Piezas.anadir(l, t);
            j.piezas.add(t);
            j.letrero = t;
            JAULAS.add(j);
        }
    }

    private static Vec3 sitioLibre(ServerLevel l, Vec3 semilla) {
        for (int r = 0; r <= 3; r++) {
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                for (int dy = -2; dy <= 2; dy++) {
                    BlockPos b = BlockPos.containing(semilla.x + dx, semilla.y + dy, semilla.z + dz);
                    if (l.getBlockState(b).getCollisionShape(l, b).isEmpty() && l.getBlockState(b.above()).getCollisionShape(l, b.above()).isEmpty()
                            && !l.getBlockState(b.below()).getCollisionShape(l, b.below()).isEmpty()) {
                        return Vec3.atBottomCenterOf(b);
                    }
                }
            }
        }
        return semilla;
    }

    static boolean cerrada(Vec3 campana) {
        for (Jaula j : JAULAS) if (!j.libre && j.campana.distanceToSqr(campana) < 0.01) return !j.abierta;
        return false;
    }

    /** La campana ya se recogió: la jaula queda abierta para siempre. */
    static void liberar(Vec3 campana) {
        for (Jaula j : JAULAS) {
            if (j.campana.distanceToSqr(campana) < 0.01) {
                j.libre = true;
                j.barrotes.forEach(Piezas::quitar);
                j.barrotes.clear();
                j.piezas.forEach(Piezas::quitar);
                j.piezas.clear();
            }
        }
    }

    static void tick(ServerLevel l, int t) {
        if (JAULAS.isEmpty()) return;
        long jugando = l.players().stream().filter(p -> !p.isSpectator()).count();
        for (Jaula j : JAULAS) {
            if (j.libre) continue;
            ServerPlayer encima = null;
            for (ServerPlayer p : l.players()) {
                if (p.isSpectator()) continue;
                if (Math.abs(p.getX() - j.placa.x) < 0.8 && Math.abs(p.getZ() - j.placa.z) < 0.8 && Math.abs(p.getY() - j.placa.y) < 1.2) {
                    encima = p;
                    break;
                }
            }
            boolean abrir;
            if (jugando <= 1) {
                if (encima != null) {
                    j.pisada++;
                    if (j.pisada % 20 == 0 && j.pisada < SOLO_PISAR) {
                        encima.displayClientMessage(Component.literal("⚙ La jaula cede… " + (SOLO_PISAR - j.pisada) / 20 + " s").withStyle(ChatFormatting.GOLD), true);
                        l.playSound(null, BlockPos.containing(j.placa), SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 1F, 0.6F);
                    }
                    if (j.pisada == SOLO_PISAR) {
                        j.abiertaHasta = t + SOLO_ABIERTA;
                        encima.displayClientMessage(Component.literal("⚙ ¡La jaula se abrió! Tenés " + SOLO_ABIERTA / 20 + " s para llegar").withStyle(ChatFormatting.GREEN), true);
                    }
                } else {
                    j.pisada = 0;
                }
                abrir = t < j.abiertaHasta;
            } else {
                abrir = encima != null;
                if (encima != null && t % 20 == 0) {
                    encima.displayClientMessage(Component.literal("⚙ Mantenés la jaula abierta: ¡que alguien vaya a por la campana!").withStyle(ChatFormatting.GOLD), true);
                }
            }
            if (abrir != j.abierta) mover(l, j, abrir);
        }
    }

    private static void mover(ServerLevel l, Jaula j, boolean abrir) {
        j.abierta = abrir;
        for (int k = 0; k < j.barrotes.size(); k++) {
            Display.BlockDisplay b = j.barrotes.get(k);
            b.setTransformation(matriz(k, abrir));
            b.setTransformationInterpolationDuration(10);
            b.setTransformationInterpolationDelay(0);
        }
        l.playSound(null, BlockPos.containing(j.campana), abrir ? SoundEvents.IRON_DOOR_OPEN : SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.5F, 0.6F);
        l.playSound(null, BlockPos.containing(j.campana), SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 1.5F, 0.5F);
        l.sendParticles(ParticleTypes.CRIT, j.campana.x, j.campana.y + 0.6, j.campana.z, 8, 0.3, 0.3, 0.3, 0.1);
    }

    /** Paneles 0..3 alrededor de la campana y la tapa (4) arriba; abierta = todo levantado 1,6 bloques. */
    private static Transformation matriz(int k, boolean abierta) {
        float sube = abierta ? 1.6F : 0F;
        Matrix4f m = new Matrix4f();
        if (k < 4) m.translate(0, 0.45F + sube, 0).rotate(new Quaternionf().rotateY(k * (float) Math.PI / 2)).translate(0, 0, 0.42F);
        else m.translate(0, 0.9F + sube, 0);
        return new Transformation(m.scale(0.9F).translate(-0.5F, -0.5F, -0.5F));
    }

    static void quitar() {
        for (Jaula j : JAULAS) {
            j.barrotes.forEach(Piezas::quitar);
            j.piezas.forEach(Piezas::quitar);
        }
        JAULAS.clear();
    }
}
