package com.sneakyrp.sneakypatches.worldriders.mixin;

import com.sneakyrp.sneakypatches.worldriders.WorldRiders;
import io.papermc.paper.entity.TeleportFlag;
import org.bukkit.Location;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Before Paper's "no other world while carrying riders" check: takes off the riders tagged to allow it. */
@Mixin(value = CraftPlayer.class, remap = false)
abstract class PlayerTeleportMixin {
    @Inject(
        method = "teleport0(Lorg/bukkit/Location;Lorg/bukkit/event/player/PlayerTeleportEvent$TeleportCause;[Lio/papermc/paper/entity/TeleportFlag;)Z",
        at = @At("HEAD"),
        remap = false,
        require = 1,
        allow = 1
    )
    private void sneakyPatches$dismountTaggedRiders(Location location, TeleportCause cause, TeleportFlag[] flags,
                                                    CallbackInfoReturnable<Boolean> callback) {
        WorldRiders.before((Player) (Object) this, location);
    }
}
