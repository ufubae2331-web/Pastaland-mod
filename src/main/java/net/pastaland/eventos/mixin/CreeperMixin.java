package net.pastaland.eventos.mixin;

import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.pastaland.eventos.funciones.Krampus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Los Krampus que trae el evento aparecen a la fuerza (incluso cerca de las casas), así que su explosión
 * daña a los jugadores pero no rompe bloques. Los Creepers normales explotan como siempre.
 */
@Mixin(Creeper.class)
public abstract class CreeperMixin {

    @ModifyArg(method = "explodeCreeper", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerLevel;explode(Lnet/minecraft/world/entity/Entity;DDDFLnet/minecraft/world/level/Level$ExplosionInteraction;)V"),
            index = 5)
    private Level.ExplosionInteraction pastaland$krampusNoRompe(Level.ExplosionInteraction original) {
        Creeper self = (Creeper) (Object) this;
        return self.getTags().contains(Krampus.ETIQUETA) ? Level.ExplosionInteraction.NONE : original;
    }
}
