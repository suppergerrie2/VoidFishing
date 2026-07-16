package com.suppergerrie2.voidfishing;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

import java.util.Collection;

public class EventHandler {

    public static void playerDropsItemsOutOfWorld(Player player, Collection<ItemEntity> drops) {
        if(player.level().isClientSide()) return;

        var voidSavedData = getVoidSavedData((ServerLevel) player.level());

        voidSavedData.add(player, drops.stream().map(ItemEntity::getItem).toList());

        drops.clear();
    }

    private static @NotNull VoidSavedData getVoidSavedData(@NotNull ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(VoidSavedData.factory(), Constants.MOD_ID);
    }

    public static void onEntityDiesInVoid(Entity entity) {
        if(entity.level().isClientSide()) return;
        var level = (ServerLevel) entity.level();

        var voidSavedData = getVoidSavedData(level);

        if (entity instanceof ItemEntity itemEntity) {
            voidSavedData.addGlobal(itemEntity.getItem(), level.getGameTime());
        }
    }
}
