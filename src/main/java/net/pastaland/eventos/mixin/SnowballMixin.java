package net.pastaland.eventos.mixin;

import net.minecraft.world.entity.projectile.throwableitemprojectile.Snowball;
import net.minecraft.world.phys.EntityHitResult;
import net.pastaland.eventos.funciones.GuerraBolas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Guerra de bolas: retroceso extra y marcador. */
@Mixin(Snowball.class)
public abstract class SnowballMixin {

    @Inject(method = "onHitEntity", at = @At("TAIL"))
    private void pastaland$impacto(EntityHitResult resultado, CallbackInfo ci) {
        if (!((Snowball) (Object) this).level().isClientSide()) {
            GuerraBolas.alImpactar((Snowball) (Object) this, resultado.getEntity());
        }
    }
}
