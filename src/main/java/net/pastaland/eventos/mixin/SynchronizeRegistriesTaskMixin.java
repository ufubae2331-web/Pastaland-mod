package net.pastaland.eventos.mixin;

import net.minecraft.server.network.config.SynchronizeRegistriesTask;
import net.minecraft.server.packs.repository.KnownPack;
import net.pastaland.eventos.evento.ClimaInvernal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.List;

/**
 * Por defecto el servidor no envía los datos de los biomas vanilla: el cliente ya los tiene y usa su copia.
 * Durante el evento esa copia diría "en el desierto no llueve", así que se fuerza a enviar los datos
 * completos (con el clima invernal) a los jugadores que se conectan. Así ven nevar en todo el mapa
 * con un cliente vanilla. Fuera del evento el comportamiento es exactamente el de vanilla.
 */
@Mixin(SynchronizeRegistriesTask.class)
public abstract class SynchronizeRegistriesTaskMixin {

    @ModifyVariable(method = "handleResponse", at = @At("HEAD"), argsOnly = true)
    private List<KnownPack> pastaland$enviarClimaInvernal(List<KnownPack> packsDelCliente) {
        return ClimaInvernal.aplicado() ? List.of() : packsDelCliente;
    }
}
