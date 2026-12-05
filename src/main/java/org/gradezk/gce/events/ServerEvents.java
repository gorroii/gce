package org.gradezk.gce.events;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
import org.gradezk.gce.Client.Screen.ClothingItemHandler;
import org.gradezk.gce.Network.ServerSync;
import org.gradezk.gce.gcemod;

@EventBusSubscriber(modid = gcemod.MODID)
public class ServerEvents {

    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerClothingData clothingData = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());

            // Sync to the player and to everyone who should see their clothes.
            ServerSync.clothingToSelf(player, clothingData);
            ServerSync.clothingToAll(player, clothingData);
            ServerSync.rebuildSkinForAll(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Check keepInventory gamerule
            if (player.level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY)) {
                return;
            }

            // Create clothing handler to properly extract items
            ClothingItemHandler handler = new ClothingItemHandler(player);

            // Drop all clothing items by extracting them
            for (int i = 0; i < handler.getSlots(); i++) {
                ItemStack item = handler.extractItem(i, 1, false); // false = actually extract
                if (!item.isEmpty()) {
                    ItemEntity itemEntity = new ItemEntity(
                            player.level(),
                            player.getX(),
                            player.getY(),
                            player.getZ(),
                            item
                    );
                    itemEntity.setPickUpDelay(40);
                    player.level().addFreshEntity(itemEntity);
                }
            }

            // extractItem already syncs the empty data and rebuilds the skin.
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        if (event.getEntity() instanceof ServerPlayer newPlayer) {
            PlayerClothingData emptyData = PlayerClothingData.EMPTY;
            newPlayer.setData(ClothesDataComponents.PLAYER_CLOTHING.get(), emptyData);

            ServerSync.clothingToSelf(newPlayer, emptyData);
            ServerSync.clothingToAll(newPlayer, emptyData);
            ServerSync.rebuildSkinForAll(newPlayer);
        }
    }

    @SubscribeEvent
    public static void onPlayerChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerClothingData clothingData = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());
            ServerSync.clothingToSelf(player, clothingData);
            ServerSync.rebuildSkin(player);
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerClothingData clothingData = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());

            // The clone event should already have cleared this; guard anyway.
            if (!clothingData.isEmpty()) {
                clothingData = PlayerClothingData.EMPTY;
                player.setData(ClothesDataComponents.PLAYER_CLOTHING.get(), clothingData);
            }

            ServerSync.clothingToSelf(player, clothingData);
            ServerSync.clothingToAll(player, clothingData);
            ServerSync.rebuildSkinForAll(player);
        }
    }
}
