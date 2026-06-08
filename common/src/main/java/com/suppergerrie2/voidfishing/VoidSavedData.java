package com.suppergerrie2.voidfishing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.*;

public class VoidSavedData extends SavedData {

    private static final Codec<Map<UUID, List<ItemEntry>>> STORED_ITEMS_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemEntry.CODEC.listOf().xmap(ArrayList::new, l -> l));

    private static final Codec<VoidSavedData> VOID_SAVED_DATA_CODEC = RecordCodecBuilder.create(instance -> instance.group(STORED_ITEMS_CODEC.fieldOf("stored_items").forGetter(VoidSavedData::getStoredItems)).apply(instance, VoidSavedData::new));

    private final HashMap<UUID, List<ItemEntry>> storedItems;

    public VoidSavedData(Map<UUID, List<ItemEntry>> storedItems) {
        this.storedItems = new HashMap<>(storedItems);
    }

    private Map<UUID, List<ItemEntry>> getStoredItems() {
        return storedItems;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag, @NotNull HolderLookup.Provider registries) {
        STORED_ITEMS_CODEC.encodeStart(NbtOps.INSTANCE, this.storedItems).resultOrPartial(msg -> Constants.LOG.error("Failed to save void data: {}", msg)).ifPresent(v -> tag.put("stored_items", v));
        return tag;
    }

    private static VoidSavedData load(CompoundTag compoundTag, HolderLookup.Provider provider) {
        return VOID_SAVED_DATA_CODEC.parse(NbtOps.INSTANCE, compoundTag).resultOrPartial(msg -> Constants.LOG.error("Failed to load void data: {}", msg)).orElse(new VoidSavedData(new HashMap<>()));
    }

    public static Factory<VoidSavedData> factory() {
        return new Factory<>(() -> new VoidSavedData(new HashMap<>()), VoidSavedData::load, null);
    }

    public ItemStack takeRandom(UUID uuid, RandomSource random, int minItemAge, int maxItemAge, long gameTime) {
        List<ItemEntry> rawOptions = storedItems.get(uuid);
        if (rawOptions == null) return ItemStack.EMPTY;

        var options = rawOptions.stream().filter(e -> e.withinAge(minItemAge, maxItemAge, gameTime)).toList();
        if (options.isEmpty()) return ItemStack.EMPTY;

        var index = random.nextInt(options.size());

        var chosen = options.get(index);
        this.setDirty();
        rawOptions.remove(chosen);

        return chosen.stack;
    }

    public ItemStack takeRandom(RandomSource random, int minItemAge, int maxItemAge, long gameTime) {
        if (storedItems.isEmpty()) return ItemStack.EMPTY;

        List<List<ItemEntry>> items = storedItems.values().stream().toList();
        var sums = items.stream().mapToInt(l -> (int) l.stream().filter(e -> e.withinAge(minItemAge, maxItemAge, gameTime)).count()).toArray();
        var totalSum = Arrays.stream(sums).sum();
        if (totalSum <= 0) return ItemStack.EMPTY;

        int index = random.nextInt(totalSum);

        for (int i = 0; i < sums.length; i++) {
            if (sums[i] <= index) {
                index -= sums[i];
                continue;
            }

            ItemEntry result = items.get(i).stream().filter(e -> e.withinAge(minItemAge, maxItemAge, gameTime)).skip(index).findFirst().get();
            items.get(i).remove(result);
            this.setDirty();
            return result.stack;
        }

        return ItemStack.EMPTY;
    }

    public void put(Player player, Collection<ItemStack> stacks) {
        if (stacks.isEmpty()) return;

        this.setDirty();
        long gameTime = player.level().getGameTime();
        this.storedItems.computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).addAll(stacks.stream().map(s -> new ItemEntry(s, gameTime)).toList());
    }

    public boolean hasItems(UUID uuid, int minItemAge, int maxItemAge, long gameTime) {
        if (!storedItems.containsKey(uuid)) {
            return false;
        }

        for (ItemEntry entry : storedItems.get(uuid)) {
            if (entry.withinAge(minItemAge, maxItemAge, gameTime)) {
                return true;
            }
        }

        return false;
    }

    public boolean hasItems(int minItemAge, int maxItemAge, long gameTime) {
        return storedItems.values().stream().anyMatch(l -> {
            for (ItemEntry itemEntry : l) {
                if (itemEntry.withinAge(minItemAge, maxItemAge, gameTime)) {
                    return true;
                }
            }
            return false;
        });
    }

    public record ItemEntry(ItemStack stack, long droppedTime) {
        private static final Codec<ItemEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(ItemStack.CODEC.fieldOf("itemstack").forGetter(ItemEntry::stack), Codec.LONG.fieldOf("droppedTime").forGetter(ItemEntry::droppedTime)).apply(instance, ItemEntry::new));

        private boolean withinAge(int minAge, int maxAge, long currentTime) {
            var age = currentTime - droppedTime;

            return age >= minAge && age < maxAge;
        }
    }

}
