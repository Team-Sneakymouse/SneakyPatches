package com.sneakyrp.sneakypatches.worldriders.mixin;

import net.minecraft.server.level.ServerPlayer;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Lifts Paper's refusal of an API teleport to another world while anything rides the player. */
@Mixin(value = CraftPlayer.class, remap = false)
abstract class RiderRefusalMixin {
    @Redirect(
        method = "teleport0(Lorg/bukkit/Location;Lorg/bukkit/event/player/PlayerTeleportEvent$TeleportCause;[Lio/papermc/paper/entity/TeleportFlag;)Z",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerPlayer;isVehicle()Z", remap = false),
        remap = false,
        require = 1,
        allow = 1
    )
    private boolean sneakyPatches$ridersDontRefuse(ServerPlayer player) {
        return false;
    }
}
