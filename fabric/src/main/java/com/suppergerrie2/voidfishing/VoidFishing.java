package com.suppergerrie2.voidfishing;

import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;

public class VoidFishing implements ModInitializer {

    public LootPoolEntryType VOID_LOOT = Registry.register(BuiltInRegistries.LOOT_POOL_ENTRY_TYPE, ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, "void"), new LootPoolEntryType(VoidLootEntry.CODEC));

    @Override
    public void onInitialize() {
        LootTable.init(() -> VOID_LOOT);
    }
}
