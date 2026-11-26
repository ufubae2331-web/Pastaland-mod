package net.pastaland.mate.mixin;

import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.pastaland.mate.Paquete;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registra si cada jugador cargó el paquete del mate, para /mate estado y para avisarle si falló. */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class RespuestaPaqueteMixin {

    @Inject(method = "handleResourcePackResponse", at = @At("TAIL"))
    private void pastalandMate$respuesta(ServerboundResourcePackPacket paquete, CallbackInfo ci) {
        if ((Object) this instanceof ServerGamePacketListenerImpl juego && Paquete.ID.equals(paquete.id())) {
            Paquete.respuesta(juego.player, paquete.action());
        }
    }
}
