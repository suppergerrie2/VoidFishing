package com.suppergerrie2.voidfishing.mixin;

import com.llamalad7.mixinextras.expression.Definition;
import com.llamalad7.mixinextras.expression.Expression;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.suppergerrie2.voidfishing.Constants;
import com.suppergerrie2.voidfishing.LootTable;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(FishingHook.class)
public class FishingHookMixin {

    @ModifyVariable(method = "tick", name = "f", at = @At(value = "STORE", ordinal = 0))
    float modifyF(float f) {
        return voidFishing$inVoid() ? 1.0f : f;
    }

    @Definition(id = "fluidState", local = @Local(type = FluidState.class))
    @Definition(id = "is", method = "Lnet/minecraft/world/level/material/FluidState;is(Lnet/minecraft/tags/TagKey;)Z")
    @Definition(id = "WATER", field = "Lnet/minecraft/tags/FluidTags;WATER:Lnet/minecraft/tags/TagKey;")
    @Expression("fluidState.is(WATER)")
    @ModifyExpressionValue(method = "tick", at = @At(value = "MIXINEXTRAS:EXPRESSION", ordinal = 1))
    private boolean floatOnVoid(boolean original) {
        return original || voidFishing$inVoid();
    }

    @Definition(id = "blockState", local = @Local(type = BlockState.class))
    @Definition(id = "is", method = "Lnet/minecraft/world/level/block/state/BlockState;is(Lnet/minecraft/world/level/block/Block;)Z")
    // Can't get it to match on WATER sadly
    @Expression("blockState.is(?)")
    @ModifyExpressionValue(method = "catchingFish", at = @At(value = "MIXINEXTRAS:EXPRESSION"))
    private boolean voidIsWater(boolean original) {
        return original || voidFishing$inVoid();
    }

    @WrapOperation(method = "catchingFish", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private <T extends ParticleOptions> int voidBubbleParticle(ServerLevel instance, T type, double posX, double posY, double posZ, int particleCount, double xOffset, double yOffset, double zOffset, double speed, Operation<Integer> original) {
        if (!voidFishing$inVoid()) {
            return original.call(instance, type, posX, posY, posZ, particleCount, xOffset, yOffset, zOffset, speed);
        }

        return instance.sendParticles(ParticleTypes.END_ROD, posX, posY, posZ, particleCount, xOffset, yOffset, zOffset, speed);
    }

    @WrapOperation(method = "retrieve", at = @At(value = "INVOKE", target = "Lnet/minecraft/server/ReloadableServerRegistries$Holder;getLootTable(Lnet/minecraft/resources/ResourceKey;)Lnet/minecraft/world/level/storage/loot/LootTable;"))
    private net.minecraft.world.level.storage.loot.LootTable voidLootTable(ReloadableServerRegistries.Holder instance, ResourceKey<net.minecraft.world.level.storage.loot.LootTable> lootTableKey, Operation<net.minecraft.world.level.storage.loot.LootTable> original) {
        if(!voidFishing$aboveVoid()) {
            Constants.LOG.info("Not in void so falling back to default fishing loot table.");
            return original.call(instance, lootTableKey);
        }

        return instance.getLootTable(LootTable.VOID_FISHING);
    }

    @Unique
    private boolean voidFishing$inVoid() {
        var thus = (FishingHook) (Object) this;
        return thus.blockPosition().getY() < thus.level().getMinBuildHeight();
    }

    @Unique
    private boolean voidFishing$aboveVoid() {
        var thus = (FishingHook) (Object) this;

        return thus.blockPosition().getY() < thus.level().getMinBuildHeight() + 1 && thus.level().getBlockState(thus.blockPosition()).isAir();
    }

}
