package com.suppergerrie2.voidfishing;


import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Supplier;

@Mod(Constants.MOD_ID)
public class VoidFishing {

    public static final DeferredRegister<LootPoolEntryType> LOOT_POOL_ENTRY_TYPES = DeferredRegister.create(Registries.LOOT_POOL_ENTRY_TYPE, Constants.MOD_ID);

    public static final Supplier<LootPoolEntryType> VOID_LOOT = LOOT_POOL_ENTRY_TYPES.register("void", () -> new LootPoolEntryType(VoidLootEntry.CODEC));

    public VoidFishing(IEventBus eventBus) {
        LOOT_POOL_ENTRY_TYPES.register(eventBus);

        NeoForge.EVENT_BUS.addListener(this::onLivingDrops);

        LootTable.init(VOID_LOOT);
    }

    private void onLivingDrops(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player player && event.getSource().is(DamageTypes.FELL_OUT_OF_WORLD)) {
            EventHandler.playerDropsItemsOutOfWorld(player, event.getDrops());
        }
    }
}