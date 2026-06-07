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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

public class VoidSavedData extends SavedData {

    private static final Codec<Map<UUID, List<ItemStack>>> STORED_ITEMS_CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, ItemStack.CODEC.listOf().xmap(ArrayList::new, l -> l));

    private static final Codec<VoidSavedData> VOID_SAVED_DATA_CODEC = RecordCodecBuilder.create(instance -> instance.group(STORED_ITEMS_CODEC.fieldOf("stored_items").forGetter(VoidSavedData::getStoredItems)).apply(instance, VoidSavedData::new));

    private final HashMap<UUID, List<ItemStack>> storedItems;

    public VoidSavedData(Map<UUID, List<ItemStack>> storedItems) {
        this.storedItems = new HashMap<>(storedItems);
    }

    private Map<UUID, List<ItemStack>> getStoredItems() {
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

    public ItemStack takeRandom(UUID uuid, RandomSource random) {
        var options = storedItems.get(uuid);
        if (options == null || options.isEmpty()) return ItemStack.EMPTY;

        var index = random.nextInt(options.size());
        this.setDirty();

        return options.remove(index);
    }

    public ItemStack takeRandom(RandomSource random) {
        if (storedItems.isEmpty()) return ItemStack.EMPTY;

        List<List<ItemStack>> items = storedItems.values().stream().toList();
        var sums = items.stream().mapToInt(List::size).toArray();
        var totalSum = Arrays.stream(sums).sum();

        int index = random.nextInt(totalSum);

        for (int i = 0; i < sums.length; i++) {
            if(sums[i] <= index) {
                index-=sums[i];
                continue;
            }

            return items.get(i).remove(index);
        }

        return ItemStack.EMPTY;
    }

    public void put(Player player, Collection<ItemStack> stacks) {
        if (stacks.isEmpty()) return;

        this.setDirty();
        this.storedItems.computeIfAbsent(player.getUUID(), k -> new ArrayList<>()).addAll(stacks);
    }

    public boolean isEmpty(UUID uuid) {
        return !storedItems.containsKey(uuid) || storedItems.get(uuid).isEmpty();
    }

    public boolean isEmpty() {
        return storedItems.values().stream().allMatch(List::isEmpty);
    }

}
