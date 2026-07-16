package com.suppergerrie2.voidfishing.mixin;

import com.suppergerrie2.voidfishing.EventHandler;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public class EntityMixin {

    @Inject(method = "onBelowWorld", at = @At(value = "HEAD"), cancellable = true)
    private void onItemBelowWorld(CallbackInfo ci) {
        Entity entity = (Entity) (Object) this;
        if(entity.level().isClientSide()) return;

        if (entity instanceof ItemEntity) {
            EventHandler.onEntityDiesInVoid(entity);
        }
    }
}
