package net.pastaland.eventos.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.player.Player;
import net.pastaland.eventos.evento.PapaNoel;
import net.pastaland.eventos.funciones.BuenosMalos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Papá Noel prepara sus tratos según si el jugador está en la lista de buenos o de malos. */
@Mixin(WanderingTrader.class)
public abstract class WanderingTraderMixin {

    @Inject(method = "mobInteract", at = @At("HEAD"))
    private void pastaland$tratosSegunLista(Player jugador, InteractionHand mano, CallbackInfoReturnable<InteractionResult> cir) {
        WanderingTrader self = (WanderingTrader) (Object) this;
        if (jugador instanceof ServerPlayer j && PapaNoel.es(self) && !self.isTrading()) {
            BuenosMalos.prepararOfertas(self, j);
        }
    }
}
