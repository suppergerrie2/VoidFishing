package com.suppergerrie2.voidfishing;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;

import java.util.Collection;

public class EventHandler {

    public static void playerDropsItemsOutOfWorld(Player player, Collection<ItemEntity> drops) {
        if(player.level().isClientSide()) return;

        var voidSavedData = ((ServerLevel) player.level()).getDataStorage().computeIfAbsent(VoidSavedData.factory(), Constants.MOD_ID);

        voidSavedData.put(player, drops.stream().map(ItemEntity::getItem).toList());

        for (ItemEntity drop : drops) {
            drop.remove(Entity.RemovalReason.DISCARDED);
        }
    }

}
