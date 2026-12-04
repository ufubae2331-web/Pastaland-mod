package net.pastaland.eventos.mixin;

import net.minecraft.network.protocol.common.ServerboundResourcePackPacket;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.pastaland.eventos.evento.GorrosNavidad;
import net.pastaland.eventos.evento.PaqueteRecursos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registra qué jugadores han cargado el paquete de Navidad, para enviarles los gorros solo a ellos. */
@Mixin(ServerCommonPacketListenerImpl.class)
public abstract class ServerCommonPacketListenerImplMixin {

    @Inject(method = "handleResourcePackResponse", at = @At("TAIL"))
    private void pastaland$respuestaPaquete(ServerboundResourcePackPacket paquete, CallbackInfo ci) {
        if (!((Object) this instanceof ServerGamePacketListenerImpl juego) || !PaqueteRecursos.ID.equals(paquete.id())) {
            return;
        }
        PaqueteRecursos.respuesta(juego.player, paquete.action());
        switch (paquete.action()) {
            case SUCCESSFULLY_LOADED -> {
                GorrosNavidad.paqueteCargado(juego.player);
                // Lo que ya tenía alrededor se le había enviado en su versión "sin paquete": se le reenvía.
                var j = juego.player;
                j.level().getServer().execute(() -> net.pastaland.eventos.funciones.Piezas.reenviar(j));
            }
            case DECLINED, FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD, DISCARDED -> GorrosNavidad.paqueteQuitado(juego.player.getUUID());
            default -> {
            }
        }
    }
}
