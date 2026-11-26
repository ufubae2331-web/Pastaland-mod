package net.pastaland.eventos.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.state.pattern.BlockPattern;
import net.pastaland.eventos.funciones.MunecoSuerte;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Muñeco de nieve de la suerte: detecta cuando un jugador construye un gólem de nieve. */
@Mixin(CarvedPumpkinBlock.class)
public abstract class CarvedPumpkinBlockMixin {

    @Inject(method = "spawnGolemInWorld", at = @At("TAIL"))
    private static void pastaland$golemCreado(Level level, BlockPattern.BlockPatternMatch patron, Entity golem, BlockPos pos, CallbackInfo ci) {
        if (level instanceof ServerLevel server) {
            MunecoSuerte.alCrearGolem(server, golem);
        }
    }
}
