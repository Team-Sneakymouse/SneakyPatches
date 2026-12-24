package com.sneakyrp.sneakypatches.worldriders.mixin;

import com.sneakyrp.sneakypatches.worldriders.HiddenRiders;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Paper makes every player forget who an entity is hidden from when it leaves the world, unless it changes world.
 * Nobody forgets a rider that waits for its chunk with its player.
 */
@Mixin(targets = "net.minecraft.server.level.ServerLevel$EntityCallbacks", remap = false)
abstract class LeavingWorldMixin {
    @Redirect(
        method = "onTrackingEnd(Lnet/minecraft/world/entity/Entity;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/server/players/PlayerList;getPlayers()Ljava/util/List;", remap = false),
        remap = false,
        require = 1,
        allow = 1
    )
    private List<ServerPlayer> sneakyPatches$whoForgets(PlayerList players, Entity entity) {
        boolean waits = HiddenRiders.waitsWithPlayer(entity);
        ((HiddenRiders.Waiting) entity).sneakyPatches$remembered(waits);
        return waits ? List.of() : players.getPlayers();
    }
}
