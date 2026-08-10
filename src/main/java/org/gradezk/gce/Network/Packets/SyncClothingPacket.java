package org.gradezk.gce.Network.Packets;

import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
import org.gradezk.gce.Utils.SkinUtils;
import org.gradezk.gce.gcemod;

import java.util.UUID;

public record SyncClothingPacket(UUID playerUUID, PlayerClothingData data) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "sync_clothing");
    public static final Type<SyncClothingPacket> TYPE = new Type<>(ID);

    private static final StreamCodec<RegistryFriendlyByteBuf, PlayerClothingData> CLOTHING_DATA_STREAM_CODEC =
            ByteBufCodecs.fromCodecWithRegistries(PlayerClothingData.CODEC);

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncClothingPacket> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> {
                        buf.writeUUID(packet.playerUUID);
                        CLOTHING_DATA_STREAM_CODEC.encode(buf, packet.data);
                    },
                    buf -> {
                        UUID uuid = buf.readUUID();
                        PlayerClothingData data = CLOTHING_DATA_STREAM_CODEC.decode(buf);
                        return new SyncClothingPacket(uuid, data);
                    }
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncClothingPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.flow().isClientbound()) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) {
                    Player targetPlayer = mc.level.getPlayerByUUID(packet.playerUUID);
                    if (targetPlayer != null) {
                        // Set the clothing data on the correct player
                        targetPlayer.setData(ClothesDataComponents.PLAYER_CLOTHING.get(), packet.data);

                        // Force skin rebuild for this player
                        SkinUtils.invalidateCache(packet.playerUUID);

                        // Explicitly rebuild the skin now
                        SkinUtils.getOrCreateSkin(packet.playerUUID);
                    }
                }
            }
        });
    }
}