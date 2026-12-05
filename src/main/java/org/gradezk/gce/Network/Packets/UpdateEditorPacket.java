package org.gradezk.gce.Network.Packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Network.ServerSync;
import org.gradezk.gce.gcemod;
import org.gradezk.gce.server.CreationManager;

public record UpdateEditorPacket(IEditor data) implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "update_editor");
    public static final Type<UpdateEditorPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, UpdateEditorPacket> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.fromCodecWithRegistries(IEditor.CODEC),
                    UpdateEditorPacket::data,
                    UpdateEditorPacket::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(UpdateEditorPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                if (packet.data().isDone()) {
                    // Accepting the sheet either leaves the creation gate
                    // (respawn into the world) or just stores an edit.
                    CreationManager.finish(serverPlayer, packet.data());
                    return;
                }

                // Set data on server
                serverPlayer.setData(ClothesDataComponents.PLAYER_EDITOR.get(), packet.data());

                // Sync editor data and rebuild the skin on tracking clients (including self)
                ServerSync.editorToTracking(serverPlayer, packet.data());
                ServerSync.rebuildSkin(serverPlayer);
            }
        });
    }
}