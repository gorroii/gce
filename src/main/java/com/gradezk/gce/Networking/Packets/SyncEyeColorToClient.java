package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.awt.Color;
import java.util.UUID;
import java.util.function.Supplier;

public class SyncEyeColorToClient implements SimplePacket<SyncEyeColorToClient> {
    private UUID playerUUID;
    private int eyeColor;

    public SyncEyeColorToClient() {
        // For packet decoding
    }

    public SyncEyeColorToClient(UUID playerUUID, int eyeColor) {
        this.playerUUID = playerUUID;
        this.eyeColor = eyeColor;
    }

    @Override
    public void encode(SyncEyeColorToClient message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeInt(message.eyeColor);
    }

    @Override
    public SyncEyeColorToClient decode(FriendlyByteBuf buffer) {
        return new SyncEyeColorToClient(buffer.readUUID(), buffer.readInt());
    }

    @Override
    public void handle(SyncEyeColorToClient message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isClient()) {
                Minecraft mc = Minecraft.getInstance();

                if (mc.level != null) {
                    var player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                            // Add alpha channel (0xFF) if not present
                            int colorWithAlpha = (message.eyeColor & 0xFFFFFF) | 0xFF000000;
                            cap.setEyecolor(new Color(colorWithAlpha, true));
                        });
                        SkinUtils.ClearCache(player);
                    }
                }
            }
        });
        context.setPacketHandled(true);
    }
}