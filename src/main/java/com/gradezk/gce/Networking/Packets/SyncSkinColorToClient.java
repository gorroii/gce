package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.awt.Color;
import java.util.UUID;
import java.util.function.Supplier;

public class SyncSkinColorToClient implements SimplePacket<SyncSkinColorToClient> {
    private UUID playerUUID;
    private int skinColor;

    public SyncSkinColorToClient() {
        // For packet decoding
    }

    public SyncSkinColorToClient(UUID playerUUID, int skinColor) {
        this.playerUUID = playerUUID;
        this.skinColor = skinColor;
    }

    @Override
    public void encode(SyncSkinColorToClient message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeInt(message.skinColor);
    }

    @Override
    public SyncSkinColorToClient decode(FriendlyByteBuf buffer) {
        return new SyncSkinColorToClient(buffer.readUUID(), buffer.readInt());
    }

    @Override
    public void handle(SyncSkinColorToClient message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isClient()) {
                Minecraft mc = Minecraft.getInstance();

                if (mc.level != null) {
                    var player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                            cap.setSkincolor(new Color(message.skinColor));
                        });
                        SkinUtils.ClearCache(player);
                    }
                }
            }
        });
        context.setPacketHandled(true);
    }
}