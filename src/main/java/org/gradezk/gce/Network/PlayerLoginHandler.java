package org.gradezk.gce.Network;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
import org.gradezk.gce.Network.Packets.SyncClothingPacket;
import org.gradezk.gce.Network.Packets.SyncEditorPacket;
import org.gradezk.gce.gcemod;

@EventBusSubscriber(modid = gcemod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class PlayerLoginHandler {

    // Fires when a player logs in - sync all data to their client
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        PlayerClothingData clothingData = serverPlayer.getData(ClothesDataComponents.PLAYER_CLOTHING.get());
        IEditor editorData = serverPlayer.getData(ClothesDataComponents.PLAYER_EDITOR.get());

        PacketDistributor.sendToPlayer(serverPlayer, new SyncClothingPacket(serverPlayer.getUUID(),clothingData));
        PacketDistributor.sendToPlayer(serverPlayer, new SyncEditorPacket(serverPlayer.getUUID(), editorData));
    }

    // Fires when a player respawns - sync again because respawn creates a new entity
    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        PlayerClothingData clothingData = serverPlayer.getData(ClothesDataComponents.PLAYER_CLOTHING.get());
        IEditor editorData = serverPlayer.getData(ClothesDataComponents.PLAYER_EDITOR.get());

        PacketDistributor.sendToPlayer(serverPlayer, new SyncClothingPacket(serverPlayer.getUUID(),clothingData));
        PacketDistributor.sendToPlayer(serverPlayer, new SyncEditorPacket(serverPlayer.getUUID(), editorData));
    }

    // Fires when a player changes dimension - sync again for same reason
    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        PlayerClothingData clothingData = serverPlayer.getData(ClothesDataComponents.PLAYER_CLOTHING.get());
        IEditor editorData = serverPlayer.getData(ClothesDataComponents.PLAYER_EDITOR.get());

        PacketDistributor.sendToPlayer(serverPlayer, new SyncClothingPacket(serverPlayer.getUUID(),clothingData));
        PacketDistributor.sendToPlayer(serverPlayer, new SyncEditorPacket(serverPlayer.getUUID(), editorData));
    }
}