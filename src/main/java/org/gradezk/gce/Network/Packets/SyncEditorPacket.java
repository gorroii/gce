package org.gradezk.gce.Network.Packets;

import net.minecraft.client.Minecraft;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Utils.SkinUtils;
import org.gradezk.gce.gcemod;

import java.util.UUID;

public record SyncEditorPacket(UUID playerUUID, IEditor data) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "sync_editor");
    public static final Type<SyncEditorPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, SyncEditorPacket> STREAM_CODEC =
            StreamCodec.composite(
                    UUIDUtil.STREAM_CODEC,
                    SyncEditorPacket::playerUUID,
                    ByteBufCodecs.fromCodecWithRegistries(IEditor.CODEC),
                    SyncEditorPacket::data,
                    SyncEditorPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(SyncEditorPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.flow().isClientbound()) {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) {
                    Player targetPlayer = mc.level.getPlayerByUUID(packet.playerUUID);
                    if (targetPlayer != null) {
                        targetPlayer.setData(ClothesDataComponents.PLAYER_EDITOR.get(), packet.data());
                        SkinUtils.invalidateCache(packet.playerUUID);
                        SkinUtils.getOrCreateSkin(packet.playerUUID);
                    }
                }
            }
        });
    }
}