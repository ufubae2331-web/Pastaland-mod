package net.pastaland.eventos.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.item.trading.MerchantOffer;
import net.pastaland.eventos.evento.PapaNoel;
import net.pastaland.eventos.funciones.BuenosMalos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Comercios: cuentan como buenas acciones y llevan la cuenta de tratos con Papá Noel. */
@Mixin(AbstractVillager.class)
public abstract class AbstractVillagerMixin {

    @Inject(method = "notifyTrade", at = @At("HEAD"))
    private void pastaland$trato(MerchantOffer oferta, CallbackInfo ci) {
        AbstractVillager self = (AbstractVillager) (Object) this;
        if (!(self.getTradingPlayer() instanceof ServerPlayer jugador)) return;
        if (self instanceof WanderingTrader santa && PapaNoel.es(santa)) {
            BuenosMalos.alTratoConPapaNoel(santa, jugador, oferta);
        } else {
            BuenosMalos.alComerciar(jugador, self);
        }
    }
}
