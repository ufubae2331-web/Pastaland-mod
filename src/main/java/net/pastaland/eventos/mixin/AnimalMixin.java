package net.pastaland.eventos.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.pastaland.eventos.funciones.BuenosMalos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Criar animales cuenta como buena acción. */
@Mixin(Animal.class)
public abstract class AnimalMixin {

    @Inject(method = "setInLove", at = @At("HEAD"))
    private void pastaland$criar(Player jugador, CallbackInfo ci) {
        if (jugador instanceof ServerPlayer j) BuenosMalos.alCriar(j);
    }
}
