package com.suppergerrie2.voidfishing;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.*;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class VoidLootEntry extends LootPoolSingletonContainer {

    public static final MapCodec<VoidLootEntry> CODEC = RecordCodecBuilder.mapCodec(inst ->
            inst.group(LootPoolEntries.CODEC.fieldOf("fallback").forGetter(v -> v.fallback))
                    .and(singletonFields(inst))
                    .apply(inst, VoidLootEntry::new));

    private final LootPoolEntryContainer fallback;

    protected VoidLootEntry(LootPoolEntryContainer fallback, int weight, int quality, List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        super(weight, quality, conditions, functions);
        this.fallback = fallback;
    }

    @Override
    public @NotNull LootPoolEntryType getType() {
        return LootTable.VOID_FISHING_LOOT_ENTRY.get();
    }

    @Override
    public boolean expand(LootContext lootContext, @NotNull Consumer<LootPoolEntry> entryConsumer) {
        var voidStorage = lootContext.getLevel().getDataStorage().get(VoidSavedData.factory(), Constants.MOD_ID);
        var uuid = getUuid(lootContext);
        // If there is nothing stored, or we cannot determine the player, or the player has nothing stored in the void
        // then run the fallback.
        if (voidStorage == null || uuid == null || voidStorage.isEmpty(uuid)) {
            return fallback.expand(lootContext, entryConsumer);
        }

        return super.expand(lootContext, entryConsumer);
    }

    @Override
    protected void createItemStack(@NotNull Consumer<ItemStack> stackConsumer, @NotNull LootContext lootContext) {
        var voidStorage = lootContext.getLevel().getDataStorage().get(VoidSavedData.factory(), Constants.MOD_ID);
        if (voidStorage == null) {
            return;
        }

        UUID uuid = getUuid(lootContext);

        if (uuid == null) {
            Constants.LOG.warn("Failed to determine player for void loot entry.");
            return;
        }

        var stack = voidStorage.takeRandom(uuid, lootContext.getRandom());

        stackConsumer.accept(stack);
    }

    private static @Nullable UUID getUuid(@NotNull LootContext lootContext) {
        Entity thisEntity = lootContext.getParamOrNull(LootContextParams.THIS_ENTITY);
        switch (thisEntity) {
            case Player player -> {
                return player.getUUID();
            }
            case FishingHook fishingHook -> {
                Player player = fishingHook.getPlayerOwner();
                if (player != null) {
                    return player.getUUID();
                }
                return null;
            }
            case null, default -> {
                return null;
            }
        }
    }
}
