package com.suppergerrie2.voidfishing;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;

import java.util.function.Supplier;

public class LootTable {

    public static ResourceKey<net.minecraft.world.level.storage.loot.LootTable> VOID_FISHING = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "void_fishing"));
    public static Supplier<LootPoolEntryType> VOID_FISHING_LOOT_ENTRY;

    public static void init(Supplier<LootPoolEntryType> voidLoot) {
        VOID_FISHING_LOOT_ENTRY = voidLoot;
    }
}