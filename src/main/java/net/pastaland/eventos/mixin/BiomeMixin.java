package net.pastaland.eventos.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.pastaland.eventos.PastaLandEventos;
import net.pastaland.eventos.evento.ClimaInvernal;
import net.pastaland.eventos.evento.GestorEvento;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Evita que el evento congele ríos, lagos, granjas o canales de agua en biomas cálidos
 * (a menos que la opción {@code congelarAgua} esté activada). Los biomas fríos de verdad no se tocan.
 */
@Mixin(Biome.class)
public abstract class BiomeMixin {

    @Inject(method = "shouldFreeze(Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Z)Z",
            at = @At("HEAD"), cancellable = true)
    private void pastaland$noCongelarAguaCalida(LevelReader level, BlockPos pos, boolean mustBeAtEdge,
                                                CallbackInfoReturnable<Boolean> cir) {
        if (GestorEvento.activo()
                && !PastaLandEventos.config().congelarAgua
                && ClimaInvernal.esBiomaEnfriado((Biome) (Object) this)) {
            cir.setReturnValue(false);
        }
    }
}
