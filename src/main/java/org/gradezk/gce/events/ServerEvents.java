package org.gradezk.gce.events;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
import org.gradezk.gce.Client.Screen.ClothingItemHandler;
import org.gradezk.gce.Network.Packets.RebuildSkinPacket;
import org.gradezk.gce.Network.Packets.SyncClothingPacket;
import org.gradezk.gce.gcemod;

@EventBusSubscriber(modid = gcemod.MODID)
public class ServerEvents {

    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            // Get the player's clothing data
            PlayerClothingData clothingData = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());

            // Sync clothing data to the joining player (so they see their own clothes)
            PacketDistributor.sendToPlayer(player, new SyncClothingPacket(player.getUUID(),clothingData));

            // Sync this player's clothing data to all other online players
            // so they see the joining player's clothes
            PacketDistributor.sendToAllPlayers(new SyncClothingPacket(player.getUUID(),clothingData));

            // Trigger skin rebuild for this player on all clients
            // This ensures the joining player's skin displays correctly for everyone
            PacketDistributor.sendToAllPlayers(new RebuildSkinPacket(player.getUUID()));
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
                    // Create item entity at player's position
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

            // The extractItem calls already triggered sendUpdates() which syncs the empty data and rebuilds skin
            // No need for additional sync calls here
        }
    }

    @SubscribeEvent
    public static void onPlayerClone(PlayerEvent.Clone event) {
        // This handles player respawn after death
        // The dead player already dropped all items and had their data cleared
        // So the new player should start with empty clothing

        if (event.getEntity() instanceof ServerPlayer newPlayer) {
            // Use the existing EMPTY constant
            PlayerClothingData emptyData = PlayerClothingData.EMPTY;

            // Set the empty data on the new player
            newPlayer.setData(ClothesDataComponents.PLAYER_CLOTHING.get(), emptyData);

            // Sync to all players
            PacketDistributor.sendToPlayer(newPlayer, new SyncClothingPacket(newPlayer.getUUID(),emptyData));
            PacketDistributor.sendToAllPlayers(new SyncClothingPacket(newPlayer.getUUID(),emptyData));
            PacketDistributor.sendToAllPlayers(new RebuildSkinPacket(newPlayer.getUUID()));
        }
    }

    @SubscribeEvent
    public static void onPlayerChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerClothingData clothingData = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());

            PacketDistributor.sendToPlayer(player, new SyncClothingPacket(player.getUUID(),clothingData));
            PacketDistributor.sendToPlayer(player, new RebuildSkinPacket(player.getUUID()));
        }
    }

    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            PlayerClothingData clothingData = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());

            // Ensure data is empty (should be from clone event)
            boolean hasClothes = false;
            for (GCEClothesSlot slot : GCEClothesSlot.values()) {
                if (!clothingData.getSlot(slot).isEmpty()) {
                    hasClothes = true;
                    break;
                }
            }

            if (hasClothes) {
                clothingData = PlayerClothingData.EMPTY;
                player.setData(ClothesDataComponents.PLAYER_CLOTHING.get(), clothingData);
            }

            PacketDistributor.sendToPlayer(player, new SyncClothingPacket(player.getUUID(),clothingData));
            PacketDistributor.sendToAllPlayers(new SyncClothingPacket(player.getUUID(),clothingData));
            PacketDistributor.sendToAllPlayers(new RebuildSkinPacket(player.getUUID()));
        }
    }
}