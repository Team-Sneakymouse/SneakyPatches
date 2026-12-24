package com.sneakyrp.sneakypatches.worldriders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

/** Which riders come off before a teleport (Bukkit interfaces faked with proxies; no server is started). */
class WorldRidersTest {
    private final World here = fake(World.class, null), there = fake(World.class, null);
    private final List<Entity> riders = new ArrayList<>();
    private final Player player = player();

    @SuppressWarnings("unchecked")
    private static <T> T fake(Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] {type}, (self, method, args) -> {
            if (method.getName().equals("equals")) return self == args[0];
            if (method.getName().equals("hashCode")) return System.identityHashCode(self);
            return handler == null ? null : handler.invoke(self, method, args);
        });
    }

    private Player player() {
        return fake(Player.class, (self, method, args) -> switch (method.getName()) {
            case "getWorld" -> here;
            case "getPassengers" -> List.copyOf(riders);
            case "removePassenger" -> riders.remove((Entity) args[0]);
            default -> null;
        });
    }

    private Entity rider(String... tags) {
        Entity rider = fake(Entity.class, (self, method, args) -> method.getName().equals("getScoreboardTags") ? Set.of(tags) : null);
        riders.add(rider);
        return rider;
    }

    @Test
    void onlyTaggedRidersComeOffForAnotherWorld() {
        Entity plate = rider(WorldRiders.TAG, "NicknameEntity");
        Entity other = rider("cosmetic");
        WorldRiders.before(player, new Location(there, 0, 64, 0));
        assertEquals(List.of(other), riders);
        assertFalse(riders.contains(plate));
    }

    @Test
    void theSameWorldKeepsEveryRider() {
        rider(WorldRiders.TAG);
        WorldRiders.before(player, new Location(here, 10, 64, 10));
        assertEquals(1, riders.size());
    }

    @Test
    void aLocationWithoutAWorldIsLeftToPaper() {
        rider(WorldRiders.TAG);
        WorldRiders.before(player, new Location(null, 0, 64, 0));
        WorldRiders.before(player, null);
        assertEquals(1, riders.size());
        assertTrue(WorldRiders.crossesWorlds(here, there));
        assertFalse(WorldRiders.crossesWorlds(here, null));
    }
}
