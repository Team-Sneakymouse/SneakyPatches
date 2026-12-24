package com.sneakyrp.sneakypatches.worldriders;

import java.util.List;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;

/**
 * Paper refuses an API teleport of a player to another world while anything rides them ({@code CraftPlayer#teleport0}),
 * before any event fires, so a plugin can't make room for it. Riders that carry {@link #TAG} are taken off just before
 * such a teleport; everything else is left to Paper as it was. The plugin that put the rider on puts it back (it gets
 * an {@code EntityDismountEvent}), on arrival or, when the teleport goes wrong, where the player still is.
 */
public final class WorldRiders {
    /** Scoreboard tag of a rider that may come off for a trip to another world. */
    public static final String TAG = "teleport.dismount";

    private WorldRiders() {}

    /** Called at the start of every player API teleport. */
    public static void before(Player player, Location to) {
        if (to == null || !crossesWorlds(player.getWorld(), to.getWorld())) return;
        for (Entity rider : List.copyOf(player.getPassengers())) {
            if (rider.getScoreboardTags().contains(TAG)) player.removePassenger(rider);
        }
    }

    static boolean crossesWorlds(World from, World to) {
        return to != null && to != from;
    }
}
