package com.sneakyrp.sneakypatches.worldriders.mixin;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.portal.TeleportTransition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** The game's own "where does this passenger go when its vehicle goes there". */
@Mixin(value = Entity.class, remap = false)
public interface PassengerTransitionInvoker {
    @Invoker(value = "calculatePassengerTransition", remap = false)
    TeleportTransition sneakyPatches$passengerTransition(TeleportTransition transition, Entity passenger);
}
