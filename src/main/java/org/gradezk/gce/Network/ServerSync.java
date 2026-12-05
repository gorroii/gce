package org.gradezk.gce.Network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
import org.gradezk.gce.Network.Packets.RebuildSkinPacket;
import org.gradezk.gce.Network.Packets.SyncClothingPacket;
import org.gradezk.gce.Network.Packets.SyncEditorPacket;

/**
 * One place for every server-to-client state sync. Callers should not build
 * {@code SyncClothingPacket}/{@code SyncEditorPacket}/{@code RebuildSkinPacket}
 * by hand: the same clothing + skin-rebuild pair was previously repeated in
 * the login, respawn, death, dimension and inventory paths.
 */
public final class ServerSync {

    private ServerSync() {
    }

    /** Sends the player's clothing and editor sheet to that player only. */
    public static void playerStateToSelf(ServerPlayer player) {
        clothingToSelf(player, player.getData(ClothesDataComponents.PLAYER_CLOTHING.get()));
        editorToSelf(player, player.getData(ClothesDataComponents.PLAYER_EDITOR.get()));
    }

    public static void clothingToSelf(ServerPlayer player, PlayerClothingData data) {
        PacketDistributor.sendToPlayer(player,
                new SyncClothingPacket(player.getUUID(), data));
    }

    public static void clothingToAll(ServerPlayer player, PlayerClothingData data) {
        PacketDistributor.sendToAllPlayers(
                new SyncClothingPacket(player.getUUID(), data));
    }

    public static void editorToSelf(ServerPlayer player, IEditor data) {
        PacketDistributor.sendToPlayer(player,
                new SyncEditorPacket(player.getUUID(), data));
    }

    public static void editorToTracking(ServerPlayer player, IEditor data) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new SyncEditorPacket(player.getUUID(), data));
    }

    /** Rebuilds the player skin on their own client and on everyone tracking them. */
    public static void rebuildSkin(ServerPlayer player) {
        PacketDistributor.sendToPlayersTrackingEntityAndSelf(player,
                new RebuildSkinPacket(player.getUUID()));
    }

    /** Rebuilds the player skin on every connected client. */
    public static void rebuildSkinForAll(ServerPlayer player) {
        PacketDistributor.sendToAllPlayers(
                new RebuildSkinPacket(player.getUUID()));
    }
}
