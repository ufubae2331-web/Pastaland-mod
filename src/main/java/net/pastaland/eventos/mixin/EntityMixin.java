package net.pastaland.eventos.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.pastaland.eventos.evento.GorrosNavidad;
import net.pastaland.eventos.funciones.Duendes;
import net.pastaland.eventos.funciones.Piezas;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Gorros y decoraciones temporales: nunca se guardan en el mundo. Los gorros, además, solo se envían a
 * quien tiene el paquete de recursos.
 */
@Mixin(Entity.class)
public abstract class EntityMixin {

    private boolean pastaland$esGorro() {
        Entity self = (Entity) (Object) this;
        return self instanceof Display.ItemDisplay && self.getTags().contains(GorrosNavidad.ETIQUETA);
    }

    @Inject(method = "shouldBeSaved", at = @At("HEAD"), cancellable = true)
    private void pastaland$noGuardarGorros(CallbackInfoReturnable<Boolean> cir) {
        if (pastaland$esGorro() || ((Entity) (Object) this).getTags().contains(Piezas.ETIQUETA)) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "broadcastToPlayer", at = @At("HEAD"), cancellable = true)
    private void pastaland$soloConPaquete(ServerPlayer jugador, CallbackInfoReturnable<Boolean> cir) {
        Entity self = (Entity) (Object) this;
        if ((pastaland$esGorro() || self.getTags().contains(Duendes.SOLO_PAQUETE)) && !GorrosNavidad.puedeVer(jugador)) {
            cir.setReturnValue(false);
        } else if (self.getTags().contains(Piezas.SIN_PAQUETE) && GorrosNavidad.puedeVer(jugador)) {
            // Versión de bloques de algo que tiene modelo 3D: quien tiene el paquete ve el modelo.
            cir.setReturnValue(false);
        } else if (Duendes.tieneAspecto(self) && GorrosNavidad.puedeVer(jugador)) {
            // Quien tiene el paquete ve el maniquí con la skin de duende, no el aldeano.
            cir.setReturnValue(false);
        }
    }
}
