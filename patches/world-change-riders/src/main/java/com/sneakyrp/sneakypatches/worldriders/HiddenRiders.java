package com.sneakyrp.sneakypatches.worldriders;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Who a player's rider is hidden from (or shown to), while it waits outside the world. A player teleports into a chunk
 * that isn't loaded without waiting for it; their riders move there with them, and are out of the world until it is.
 */
public final class HiddenRiders {
    private HiddenRiders() {}

    /** Every entity has this. */
    public interface Waiting {
        /** Whether the players still know who this entity is hidden from, although it left the world. */
        void sneakyPatches$remembered(boolean remembered);
    }

    /**
     * Whether {@code entity}, which is leaving the world, only waits for its chunk with the player it rides, directly or
     * on top of something else. An entity on its own has no chunk coming: the one it is in unloads.
     */
    public static boolean waitsWithPlayer(Entity entity) {
        if (entity.isRemoved()) return false;
        for (Entity vehicle = entity.getVehicle(); vehicle != null; vehicle = vehicle.getVehicle()) {
            if (vehicle instanceof ServerPlayer) return true;
        }
        return false;
    }

    /** Every player forgets who {@code entity} is hidden from, as Paper does for an entity removed from the world. */
    public static void forget(Entity entity) {
        for (ServerPlayer player : entity.level().getServer().getPlayerList().getPlayers()) {
            player.getBukkitEntity().onEntityRemove(entity);
        }
    }
}
