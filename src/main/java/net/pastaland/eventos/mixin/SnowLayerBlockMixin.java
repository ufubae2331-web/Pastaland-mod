package net.pastaland.eventos.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.evento.GestorEvento;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Cuando el evento termina, la nieve que quedó en biomas cálidos se derrite poco a poco (capa a capa),
 * así el mapa vuelve a la normalidad sin que nadie tenga que limpiarlo. En biomas fríos la nieve se queda.
 */
@Mixin(SnowLayerBlock.class)
public abstract class SnowLayerBlockMixin {

    /** 1 de cada N ticks aleatorios derrite una capa: el deshielo tarda unos minutos y se ve natural. */
    private static final int PROBABILIDAD_DESHIELO = 3;

    @Inject(method = "randomTick", at = @At("HEAD"), cancellable = true)
    private void pastaland$derretirTrasElEvento(BlockState state, ServerLevel level, BlockPos pos, RandomSource random,
                                                CallbackInfo ci) {
        if (GestorEvento.activo()
                || !PastaLandEventos.config().derretirAlTerminar
                || level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (!level.getBiome(pos).value().warmEnoughToRain(pos, level.getSeaLevel())) {
            return; // Bioma frío de verdad: su nieve es natural.
        }
        if (random.nextInt(PROBABILIDAD_DESHIELO) != 0) {
            return;
        }
        int capas = state.getValue(SnowLayerBlock.LAYERS);
        if (capas > 1) {
            level.setBlockAndUpdate(pos, state.setValue(SnowLayerBlock.LAYERS, capas - 1));
        } else {
            level.removeBlock(pos, false);
        }
        ci.cancel();
    }
}
