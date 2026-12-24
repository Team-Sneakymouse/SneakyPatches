package com.sneakyrp.sneakypatches.worldriders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Reads the pinned Paper classes (no Minecraft is started) and checks what the patch relies on. A failure after a
 * Paper upgrade means: reread ServerPlayer#teleport, Entity#teleportCrossDimension, CraftPlayer#teleport0 and
 * ServerLevel$EntityCallbacks#onTrackingEnd before shipping.
 */
class PaperTargetTest {
    private static final String ENTITY = "net/minecraft/world/entity/Entity";
    private static final String PLAYER = "net/minecraft/server/level/ServerPlayer";
    private static final String LEVEL = "net/minecraft/server/level/ServerLevel";
    private static final String TRANSITION = "net/minecraft/world/level/portal/TeleportTransition";
    private static final String CRAFT_PLAYER = "org/bukkit/craftbukkit/entity/CraftPlayer";
    private static final String CRAFT_ENTITY = "org/bukkit/craftbukkit/entity/CraftEntity";
    private static final String TELEPORT0_DESC =
        "(Lorg/bukkit/Location;Lorg/bukkit/event/player/PlayerTeleportEvent$TeleportCause;[Lio/papermc/paper/entity/TeleportFlag;)Z";

    private static ClassNode read(String name) throws IOException {
        var node = new ClassNode();
        try (var stream = PaperTargetTest.class.getClassLoader().getResourceAsStream(name + ".class")) {
            assertNotNull(stream, "Paper development server must be on the test classpath: " + name);
            new ClassReader(stream).accept(node, 0);
        }
        return node;
    }

    private static MethodNode method(ClassNode type, String name, String desc) {
        var found = type.methods.stream().filter(m -> m.name.equals(name) && m.desc.equals(desc)).toList();
        assertEquals(1, found.size(), type.name + "." + name + desc);
        return found.getFirst();
    }

    private static MethodNode method(ClassNode type, String name) {
        var found = type.methods.stream().filter(m -> m.name.equals(name)).toList();
        assertEquals(1, found.size(), type.name + "." + name);
        return found.getFirst();
    }

    private static MethodNode playerTeleport() throws IOException {
        return method(read(PLAYER), "teleport", "(L" + TRANSITION + ";)L" + PLAYER + ";");
    }

    private static Predicate<AbstractInsnNode> call(String name) {
        return insn -> insn instanceof MethodInsnNode call && call.name.equals(name);
    }

    private static Predicate<AbstractInsnNode> field(int opcode, String owner, String name) {
        return insn -> insn instanceof FieldInsnNode field && field.getOpcode() == opcode
            && field.owner.equals(owner) && field.name.equals(name);
    }

    private static List<Integer> positions(MethodNode method, Predicate<AbstractInsnNode> wanted) {
        List<Integer> found = new ArrayList<>();
        for (int i = 0; i < method.instructions.size(); i++) if (wanted.test(method.instructions.get(i))) found.add(i);
        return found;
    }

    private static int only(MethodNode method, String what, Predicate<AbstractInsnNode> wanted) {
        var found = positions(method, wanted);
        assertEquals(1, found.size(), what + " in " + method.name);
        return found.getFirst();
    }

    private static int startOfOtherWorldPart(MethodNode teleport) {
        return only(teleport, "the start of the other-world part", field(Opcodes.PUTFIELD, PLAYER, "isChangingDimension"));
    }

    private static int first(MethodNode method, String what, Predicate<AbstractInsnNode> wanted) {
        var found = positions(method, wanted);
        assertTrue(!found.isEmpty(), what + " in " + method.name);
        return found.getFirst();
    }

    @Test
    void theApiTeleportRefusesRidersInOnePlace() throws IOException {
        var teleport = method(read(CRAFT_PLAYER), "teleport0", TELEPORT0_DESC);
        only(teleport, "the check for riders", call("isVehicle"));
        var entity = read(CRAFT_ENTITY);
        method(entity, "teleport0", TELEPORT0_DESC);
        long callers = entity.methods.stream().filter(m -> !positions(m, call("teleport0")).isEmpty()).count();
        assertTrue(callers >= 2, "teleport and teleportAsync must both go through teleport0");
    }

    /** The riders leave after the event was accepted and before the player does, and mount before anyone is told. */
    @Test
    void ridersTravelInsideTheOtherWorldPart() throws IOException {
        var teleport = playerTeleport();
        int cancelled = only(teleport, "the event's answer", call("isCancelled"));
        int offOwnVehicle = only(teleport, "the player getting off their own vehicle", call("removeVehicle"));
        int sameWorldDone = first(teleport, "the end of the same-world part", call("onTransition"));
        int leaving = startOfOtherWorldPart(teleport);
        int removed = only(teleport, "the player leaving the old world", call("removePlayerImmediately"));
        int added = only(teleport, "the player entering the new world", insn -> insn instanceof MethodInsnNode call
            && call.owner.equals(LEVEL) && call.name.equals("addDuringTeleport") && call.desc.equals("(L" + ENTITY + ";)V"));
        int told = only(teleport, "PlayerChangedWorldEvent", insn -> insn instanceof MethodInsnNode call
            && call.name.equals("<init>") && call.owner.endsWith("/PlayerChangedWorldEvent"));
        var order = List.of(cancelled, offOwnVehicle, sameWorldDone, leaving, removed, added, told);
        assertEquals(order.stream().sorted().toList(), order);
    }

    /** The hook reads the destination from the parameter, so a listener's change must be stored back into it. */
    @Test
    void aChangedDestinationReplacesTheParameter() throws IOException {
        var teleport = playerTeleport();
        int leaving = startOfOtherWorldPart(teleport);
        int changed = only(teleport, "the changed destination", call("withChangedLocation"));
        int stored = only(teleport, "the parameter being replaced",
            insn -> insn instanceof VarInsnNode var && var.getOpcode() == Opcodes.ASTORE && var.var == 1);
        assertTrue(changed < stored && stored < leaving);
    }

    /** What the patch copies for players is what Paper does for every other vehicle. */
    @Test
    void otherVehiclesCarryTheirPassengersTheSameWay() throws IOException {
        var entity = read(ENTITY);
        method(entity, "calculatePassengerTransition", "(L" + TRANSITION + ";L" + ENTITY + ";)L" + TRANSITION + ";");
        method(entity, "removeVehicle", "(Z)V");
        var teleport = method(entity, "teleportCrossDimension");
        var order = List.of(
            only(teleport, "passengers off", call("ejectPassengers")),
            only(teleport, "their destination", call("calculatePassengerTransition")),
            only(teleport, "their trip", call("teleport")),
            only(teleport, "the vehicle's arrival", call("addDuringTeleport")),
            only(teleport, "passengers on", call("startRiding")));
        assertEquals(order.stream().sorted().toList(), order);
    }

    /** A rider's own rotation is kept by asking for a turn of nothing, which must be read as relative all the way. */
    @Test
    void aTurnOfNothingKeepsARidersRotation() throws IOException {
        var ride = method(read(ENTITY), "calculatePassengerTransition");
        var place = method(read(ENTITY.replace("Entity", "PositionMoveRotation")), "calculateAbsolute");
        for (String axis : List.of("Y_ROT", "X_ROT")) {
            var relative = field(Opcodes.GETSTATIC, ENTITY.replace("Entity", "Relative"), axis);
            only(ride, "relative " + axis, relative);
            only(place, "relative " + axis, relative);
        }
    }

    /** Players forget who an entity is hidden from in one place when it leaves the world, whatever the reason. */
    @Test
    void playersForgetALeavingEntityInOnePlace() throws IOException {
        var left = method(read(LEVEL + "$EntityCallbacks"), "onTrackingEnd", "(L" + ENTITY + ";)V");
        int exempt = only(left, "the exemption for world changes",
            field(Opcodes.GETSTATIC, ENTITY + "$RemovalReason", "CHANGED_DIMENSION"));
        int players = only(left, "the players who forget", call("getPlayers"));
        int forget = only(left, "forgetting", call("onEntityRemove"));
        assertTrue(exempt < players && players < forget);
    }

    /** A removal tells the world after its reason is set, so a rider removed while it waits can be forgotten there. */
    @Test
    void aRemovalHasItsReasonBeforeTheWorldIsTold() throws IOException {
        var removed = method(read(ENTITY), "setRemoved", "(L" + ENTITY + "$RemovalReason;Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;)V");
        int reason = only(removed, "the reason", field(Opcodes.PUTFIELD, ENTITY, "removalReason"));
        int told = only(removed, "the world being told", call("onRemove"));
        assertTrue(reason < told);
    }

    /** The Bukkit object moves to the rider's new entity, and per-player hiding survives a world change. */
    @Test
    void aRiderStaysTheSameToPlugins() throws IOException {
        only(method(read(ENTITY), "restoreFrom"), "the Bukkit object being handed over", call("setHandle"));
        var left = method(read(LEVEL + "$EntityCallbacks"), "onTrackingEnd", "(L" + ENTITY + ";)V");
        int exempt = only(left, "the exemption for world changes",
            field(Opcodes.GETSTATIC, ENTITY + "$RemovalReason", "CHANGED_DIMENSION"));
        assertTrue(exempt < only(left, "players forgetting a removed entity", call("onEntityRemove")));
    }
}
