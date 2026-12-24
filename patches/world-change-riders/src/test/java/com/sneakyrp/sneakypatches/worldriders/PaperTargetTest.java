package com.sneakyrp.sneakypatches.worldriders;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Reads the pinned Paper classes (no Minecraft is started) and checks what the patch relies on: the player teleport
 * method it hooks, that it is where Paper refuses players with riders, and that the async teleport goes through it.
 * A failure after a Paper upgrade means: reread CraftPlayer#teleport0 before shipping.
 */
class PaperTargetTest {
    private static final String CRAFT_PLAYER = "org/bukkit/craftbukkit/entity/CraftPlayer";
    private static final String CRAFT_ENTITY = "org/bukkit/craftbukkit/entity/CraftEntity";
    private static final String TELEPORT0 =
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

    private static boolean calls(ClassNode type, String owner, String name) {
        for (var method : type.methods) {
            for (var insn : method.instructions) {
                if (insn instanceof MethodInsnNode call && call.owner.equals(owner) && call.name.equals(name)) return true;
            }
        }
        return false;
    }

    @Test
    void thePlayerTeleportRefusesRidersForAnotherWorld() throws IOException {
        var teleport = method(read(CRAFT_PLAYER), "teleport0", TELEPORT0);
        boolean checksRiders = false;
        for (var insn : teleport.instructions) {
            if (insn instanceof MethodInsnNode call && call.name.equals("isVehicle")) checksRiders = true;
        }
        assertTrue(checksRiders, "CraftPlayer#teleport0 no longer checks for riders: is this patch still needed?");
    }

    @Test
    void asyncTeleportsGoThroughTheHookedMethod() throws IOException {
        var entity = read(CRAFT_ENTITY);
        method(entity, "teleport0", TELEPORT0);
        assertTrue(calls(entity, CRAFT_ENTITY, "teleport0"), "teleport and teleportAsync must call teleport0");
    }
}
