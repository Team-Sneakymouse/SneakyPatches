package com.sneakyrp.sneakypatches.worldriders.mixin;

import com.sneakyrp.sneakypatches.worldriders.HiddenRiders;
import net.minecraft.world.entity.Entity;
import org.bukkit.event.entity.EntityRemoveEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** An entity removed while it waits outside the world doesn't leave the world again: it is forgotten here. */
@Mixin(value = Entity.class, remap = false)
abstract class WaitingRemovalMixin implements HiddenRiders.Waiting {
    @Unique private boolean sneakyPatches$remembered;

    @Override
    public void sneakyPatches$remembered(boolean remembered) {
        sneakyPatches$remembered = remembered;
    }

    @Inject(
        method = "setRemoved(Lnet/minecraft/world/entity/Entity$RemovalReason;Lorg/bukkit/event/entity/EntityRemoveEvent$Cause;)V",
        at = @At(value = "INVOKE", shift = At.Shift.AFTER, remap = false,
            target = "Lnet/minecraft/world/level/entity/EntityInLevelCallback;onRemove(Lnet/minecraft/world/entity/Entity$RemovalReason;)V"),
        remap = false,
        require = 1,
        allow = 1
    )
    private void sneakyPatches$forget(Entity.RemovalReason reason, EntityRemoveEvent.Cause cause, CallbackInfo callback) {
        Entity entity = (Entity) (Object) this;
        if (!sneakyPatches$remembered || entity.getRemovalReason() == Entity.RemovalReason.CHANGED_DIMENSION) return;
        sneakyPatches$remembered = false;
        HiddenRiders.forget(entity);
    }
}
