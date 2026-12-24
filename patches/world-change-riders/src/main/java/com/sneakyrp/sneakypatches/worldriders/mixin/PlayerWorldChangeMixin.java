package com.sneakyrp.sneakypatches.worldriders.mixin;

import com.sneakyrp.sneakypatches.worldriders.WorldRiders;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.TeleportTransition;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Every way a player changes world (API, commands, portals) runs through {@code ServerPlayer#teleport}. Its
 * other-world part starts by setting {@code isChangingDimension}, after the {@code PlayerTeleportEvent} was accepted
 * and before anything about the player has changed: the riders leave there. They mount again as soon as the player is
 * in the new world, before {@code PlayerChangedWorldEvent}.
 */
@Mixin(value = ServerPlayer.class, remap = false)
abstract class PlayerWorldChangeMixin {
    @Unique private static final String sneakyPatches$TELEPORT =
        "teleport(Lnet/minecraft/world/level/portal/TeleportTransition;)Lnet/minecraft/server/level/ServerPlayer;";

    /** The riders that are already in the new world, while their player is on the way there. */
    @Unique private List<Entity> sneakyPatches$ridersAhead;

    /** {@code transition} holds the destination the event's listeners settled on: the method reassigns its parameter. */
    @Inject(
        method = sneakyPatches$TELEPORT,
        at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, remap = false,
            target = "Lnet/minecraft/server/level/ServerPlayer;isChangingDimension:Z"),
        remap = false,
        require = 1,
        allow = 1
    )
    private void sneakyPatches$sendRidersAhead(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> callback) {
        ServerPlayer player = (ServerPlayer) (Object) this;
        if (player.isVehicle()) sneakyPatches$ridersAhead = WorldRiders.sendAhead(player, transition);
    }

    @Inject(
        method = sneakyPatches$TELEPORT,
        at = @At(value = "INVOKE", shift = At.Shift.AFTER, remap = false,
            target = "Lnet/minecraft/server/level/ServerLevel;addDuringTeleport(Lnet/minecraft/world/entity/Entity;)V"),
        remap = false,
        require = 1,
        allow = 1
    )
    private void sneakyPatches$mountRiders(TeleportTransition transition, CallbackInfoReturnable<ServerPlayer> callback) {
        List<Entity> riders = sneakyPatches$ridersAhead;
        if (riders == null) return;
        sneakyPatches$ridersAhead = null;
        WorldRiders.mount((ServerPlayer) (Object) this, riders);
    }
}
