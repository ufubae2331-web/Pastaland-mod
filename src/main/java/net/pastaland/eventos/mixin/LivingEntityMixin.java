package net.pastaland.eventos.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.pastaland.eventos.krampus.Pesadilla;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** El Krampus jefe se hace más duro cuantos más jugadores pelean contra él (ver Jefe.resistencia). */
@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    /** Invulnerabilidad tras un golpe por jugador (si no, con varios jugadores la mayoría de golpes se pierden). */
    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void pastaland$golpePorJugador(ServerLevel level, DamageSource fuente, float dano, CallbackInfoReturnable<Boolean> cir) {
        if (!Pesadilla.permitirGolpeJefe((LivingEntity) (Object) this, fuente)) cir.setReturnValue(false);
    }

    @ModifyVariable(method = "hurtServer", at = @At("HEAD"), argsOnly = true)
    private float pastaland$resistenciaJefe(float dano, ServerLevel level, DamageSource fuente) {
        return Pesadilla.escalarDanoJefe((LivingEntity) (Object) this, dano);
    }
}
