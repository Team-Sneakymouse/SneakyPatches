package com.sneakyrp.sneakypatches.worldriders;

import com.sneakyrp.sneakypatches.worldriders.mixin.PassengerTransitionInvoker;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.Vec3;

/**
 * Takes a player's riders along to another world, the way {@code Entity#teleportCrossDimension} does it for every
 * other vehicle: off, each to the new world with its own passengers, then the vehicle, then on again.
 */
public final class WorldRiders {
    private WorldRiders() {}

    /**
     * Takes the riders off {@code player}, who is about to leave for {@code transition}, and sends them there.
     *
     * @return the riders that got there. One that can't go (its own teleport was cancelled, a listener removed or
     *     moved it) stays where it is, off the player.
     */
    public static List<Entity> sendAhead(ServerPlayer player, TeleportTransition transition) {
        ServerLevel from = player.level(), to = transition.newLevel();
        loadArrival(to, PositionMoveRotation.calculateAbsolute(
            PositionMoveRotation.of(player), PositionMoveRotation.of(transition), transition.relatives()).position());

        seat(player); // riders are where the player was last tick, and travel by their offset from the player
        List<Entity> riders = player.getPassengers();
        // removeVehicle, as ServerPlayer#teleport uses for the player: stopRiding would also look for a spot to get off.
        // Forced, so that no listener can keep a rider on a player who is leaving.
        for (Entity rider : riders.reversed()) rider.removeVehicle(true);

        // Riders go where the player goes, but aren't turned with them: turning by nothing keeps the yaw and pitch of a
        // rider and of whatever rides it, and leaves a riding player's view to their client.
        TeleportTransition ride = transition.withRotation(0, 0)
            .withRelatives(Relative.union(transition.relatives(), Relative.ROTATION));
        List<Entity> arrived = new ArrayList<>(riders.size());
        for (Entity rider : riders) {
            if (!rider.isAlive() || !rider.valid || rider.isPassenger() || rider.level() != from) continue;
            Entity there = rider.teleport(((PassengerTransitionInvoker) player).sneakyPatches$passengerTransition(ride, rider));
            if (there != null) arrived.add(there);
        }
        return arrived;
    }

    /** Puts the riders that arrived back on {@code player}, who is now in the new world too. */
    public static void mount(ServerPlayer player, List<Entity> riders) {
        for (Entity rider : riders) {
            if (!rider.isRemoved() && !rider.isPassenger()) rider.startRiding(player, true, false);
        }
        seat(player);
    }

    /**
     * Loads the chunk {@code player} arrives in and keeps it until their own chunk loading holds it, two or three ticks
     * later. Without this the riders would wait outside the world for their chunk (their mount would fire no event) or
     * drop out of it again with the chunk.
     */
    private static void loadArrival(ServerLevel level, Vec3 arrival) {
        ChunkPos chunk = ChunkPos.containing(BlockPos.containing(arrival));
        level.getChunkSource().addTicketWithRadius(TicketType.PLAYER_SPAWN, chunk, 1);
        level.getChunk(chunk.x(), chunk.z());
    }

    /** Moves everything riding {@code vehicle}, however deep, to its seat. The server does this once a tick. */
    private static void seat(Entity vehicle) {
        for (Entity rider : vehicle.getPassengers()) {
            vehicle.positionRider(rider);
            seat(rider);
        }
    }
}
