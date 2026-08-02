package com.suppergerrie2.voidfishing;

import com.mojang.serialization.Codec;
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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

public class VoidLootEntry extends LootPoolSingletonContainer {

    private static final Logger LOG = LoggerFactory.getLogger(VoidLootEntry.class);

    public static final MapCodec<VoidLootEntry> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(LootPoolEntries.CODEC.fieldOf("fallback").forGetter(v -> v.fallback), Codec.BOOL.optionalFieldOf("global", false).forGetter(v -> v.global), Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("minimumItemAge", 0).forGetter(v -> v.minItemAge), Codec.intRange(0, Integer.MAX_VALUE).optionalFieldOf("maximumItemAge", Integer.MAX_VALUE).forGetter(v -> v.maxItemAge)).and(singletonFields(inst)).apply(inst, VoidLootEntry::new));

    private final LootPoolEntryContainer fallback;
    private final boolean global;
    private final int minItemAge;
    private final int maxItemAge;

    protected VoidLootEntry(LootPoolEntryContainer fallback, boolean global, int minItemAge, int maxItemAge, int weight, int quality, List<LootItemCondition> conditions, List<LootItemFunction> functions) {
        super(weight, quality, conditions, functions);
        this.fallback = fallback;
        this.global = global;
        this.minItemAge = minItemAge;
        this.maxItemAge = maxItemAge;
    }

    @Override
    public @NotNull LootPoolEntryType getType() {
        return LootTable.VOID_FISHING_LOOT_ENTRY.get();
    }

    @Override
    public boolean expand(LootContext lootContext, @NotNull Consumer<LootPoolEntry> entryConsumer) {
        var voidStorage = lootContext.getLevel().getDataStorage().get(VoidSavedData.factory(), Constants.MOD_ID);
        var uuid = getUuid(lootContext);
        long gameTime = lootContext.getLevel().getGameTime();

        // If there is nothing stored, or we cannot determine the player, or the player has nothing stored in the void
        // then run the fallback.
        if (voidStorage == null || (global ? !voidStorage.hasItems(minItemAge, maxItemAge, gameTime) : uuid == null || !voidStorage.hasItems(uuid, minItemAge, maxItemAge, gameTime))) {
            LOG.trace("Falling back: voidStorage={}, uuid={}", voidStorage, uuid);
            return fallback.expand(lootContext, entryConsumer);
        }

        LOG.trace("Expanding VoidLoot: voidStorage={}, uuid={}", voidStorage, uuid);
        return super.expand(lootContext, entryConsumer);
    }

    @Override
    protected void createItemStack(@NotNull Consumer<ItemStack> stackConsumer, @NotNull LootContext lootContext) {
        var voidStorage = lootContext.getLevel().getDataStorage().get(VoidSavedData.factory(), Constants.MOD_ID);
        if (voidStorage == null) {
            LOG.warn("Trying to create VoidLoot but no voidStorage found!");
            return;
        }

        UUID uuid = getUuid(lootContext);

        if (uuid == null) {
            LOG.warn("Failed to determine player for void loot entry.");
            return;
        }

        var stack = global ? voidStorage.takeRandom(lootContext.getRandom(), minItemAge, maxItemAge, lootContext.getLevel().getGameTime()) : voidStorage.takeRandomForPlayer(uuid, lootContext.getRandom(), minItemAge, maxItemAge, lootContext.getLevel().getGameTime());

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
