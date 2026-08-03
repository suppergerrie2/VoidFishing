package com.suppergerrie2.voidfishing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.IntStream;

public class VoidSavedData extends SavedData {

    // How many stacks to check to merge with
    private static final int CHECK_MERGE_COUNT = 32;

    private static final Codec<Map<UUID, List<ItemEntry>>> STORED_ITEMS_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemEntry.CODEC.listOf().xmap(ArrayList::new, l -> l));
    private static final Codec<List<ItemEntry>> GLOBAL_STORAGE_CODEC = Codec.list(ItemEntry.CODEC);

    private static final Codec<VoidSavedData> VOID_SAVED_DATA_CODEC = RecordCodecBuilder.create(instance -> instance.group(STORED_ITEMS_CODEC.optionalFieldOf("stored_items", new HashMap<>()).forGetter(VoidSavedData::getPlayerStoredItems), GLOBAL_STORAGE_CODEC.optionalFieldOf("global", new ArrayList<>()).forGetter(VoidSavedData::getGlobalStorage)).apply(instance, VoidSavedData::new));

    private final HashMap<UUID, List<ItemEntry>> playerStoredItems;

    private final List<ItemEntry> global;

    public VoidSavedData(Map<UUID, List<ItemEntry>> playerStoredItems, List<ItemEntry> global) {
        this.playerStoredItems = new HashMap<>(playerStoredItems);
        this.global = new ArrayList<>(global);
    }

    private Map<UUID, List<ItemEntry>> getPlayerStoredItems() {
        return playerStoredItems;
    }

    private List<ItemEntry> getGlobalStorage() {
        return this.global;
    }

    @Override
    public @NotNull CompoundTag save(@NotNull CompoundTag tag, @NotNull HolderLookup.Provider registries) {
        STORED_ITEMS_CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), this.playerStoredItems).resultOrPartial(msg -> {
            Constants.LOG.error("Failed to save per player void data: {}", msg);
            for (Map.Entry<UUID, List<ItemEntry>> entry : this.playerStoredItems.entrySet()) {
                Constants.LOG.error("Player {} had:", entry.getKey());
                for (ItemEntry itemEntry : entry.getValue()) {
                    Constants.LOG.error("{}", itemEntry.stack);
                }
            }
        }).ifPresent(v -> tag.put("stored_items", v));
        GLOBAL_STORAGE_CODEC.encodeStart(RegistryOps.create(NbtOps.INSTANCE, registries), this.global).resultOrPartial(msg -> {
            Constants.LOG.error("Failed to save global void data: {}", msg);
            for (ItemEntry entry : global) {
                Constants.LOG.error("{}", entry);
            }
        }).ifPresent(v -> tag.put("global", v));
        return tag;
    }

    private static VoidSavedData load(CompoundTag compoundTag, HolderLookup.Provider registries) {
        return VOID_SAVED_DATA_CODEC.parse(RegistryOps.create(NbtOps.INSTANCE, registries), compoundTag).resultOrPartial(msg -> Constants.LOG.error("Failed to load void data: {}", msg)).orElse(new VoidSavedData(new HashMap<>(), new ArrayList<>()));
    }

    public static Factory<VoidSavedData> factory() {
        return new Factory<>(() -> new VoidSavedData(new HashMap<>(), new ArrayList<>()), VoidSavedData::load, null);
    }

    public ItemStack takeRandomForPlayer(UUID uuid, RandomSource random, int minItemAge, int maxItemAge, long gameTime) {
        List<ItemEntry> rawOptions = playerStoredItems.get(uuid);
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
        if (playerStoredItems.isEmpty() && global.isEmpty()) return ItemStack.EMPTY;

        List<List<ItemEntry>> items = playerStoredItems.values().stream().toList();
        var sums =
                IntStream.concat(
                        items.stream().mapToInt(l -> (int) l.stream().filter(e -> e.withinAge(minItemAge, maxItemAge, gameTime)).count()),
                        IntStream.of(Math.toIntExact(global.stream().filter(e -> e.withinAge(0, maxItemAge, gameTime)).count()))
                ).toArray();
        var totalSum = Arrays.stream(sums).sum();
        if (totalSum <= 0) return ItemStack.EMPTY;

        int index = random.nextInt(totalSum);

        for (int i = 0; i < items.size(); i++) {
            if (sums[i] <= index) {
                index -= sums[i];
                continue;
            }

            ItemEntry result = items.get(i).stream().filter(e -> e.withinAge(minItemAge, maxItemAge, gameTime)).skip(index).findFirst().get();
            items.get(i).remove(result);
            this.setDirty();
            return result.stack;
        }

        ItemEntry result = global.stream().filter(e -> e.withinAge(0, maxItemAge, gameTime)).skip(index).findFirst().get();
        global.remove(result);
        this.setDirty(true);

        return result.stack;
    }

    public void add(Player player, Collection<ItemStack> stacks) {
        if (stacks.isEmpty()) return;

        this.setDirty();
        long gameTime = player.level().getGameTime();
        this.playerStoredItems.computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).addAll(stacks.stream().map(s -> new ItemEntry(s, gameTime)).toList());
    }

    public void addGlobal(ItemStack stack, long gameTime) {
        this.setDirty();

        if (!stack.isStackable()) {
            global.add(new ItemEntry(stack, gameTime));
            return;
        }

        for (int i = Math.max(global.size() - CHECK_MERGE_COUNT, 0); i < global.size() && !stack.isEmpty(); i++) {
            var existingEntry = global.get(i);
            ItemStack existingStack = existingEntry.stack;

            if (existingStack.isStackable() && ItemStack.isSameItemSameComponents(stack, existingStack)) {
                var newCount = Math.min(existingStack.getMaxStackSize(), existingStack.getCount() + stack.getCount());
                var moved = newCount - existingStack.getCount();
                existingStack.setCount(newCount);
                stack.setCount(stack.getCount() - moved);
            }
        }

        if (!stack.isEmpty()) {
            global.add(new ItemEntry(stack, gameTime));
        }
    }

    public boolean hasItems(UUID uuid, int minItemAge, int maxItemAge, long gameTime) {
        if (!playerStoredItems.containsKey(uuid)) {
            return false;
        }

        for (ItemEntry entry : playerStoredItems.get(uuid)) {
            if (entry.withinAge(minItemAge, maxItemAge, gameTime)) {
                return true;
            }
        }

        return false;
    }

    public boolean hasItems(int minItemAge, int maxItemAge, long gameTime) {
        // TODO: Config options for the 'global' non player items
        return global.stream().anyMatch(i -> i.withinAge(0, maxItemAge, gameTime)) || playerStoredItems.values().stream().anyMatch(l -> {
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
