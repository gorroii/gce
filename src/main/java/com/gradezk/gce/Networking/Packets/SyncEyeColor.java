package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Networking.GCENetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.awt.Color;
import java.util.function.Supplier;

public class SyncEyeColor implements SimplePacket<SyncEyeColor> {
    private int eyeColor;
    
    public SyncEyeColor() {
        // For packet decoding
    }
    
    public SyncEyeColor(int eyeColor) {
        this.eyeColor = eyeColor;
    }
    
    @Override
    public void encode(SyncEyeColor message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.eyeColor);
    }
    
    @Override
    public SyncEyeColor decode(FriendlyByteBuf buffer) {
        return new SyncEyeColor(buffer.readInt());
    }

    @Override
    public void handle(SyncEyeColor message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isServer()) {
                ServerPlayer player = context.getSender();
                if (player != null) {
                    player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                        // Add alpha channel (0xFF) if not present
                        int colorWithAlpha = (message.eyeColor & 0xFFFFFF) | 0xFF000000;
                        cap.setEyecolor(new Color(colorWithAlpha, true));

                        // Sync back ONLY to the sender client (for live preview)
                        GCENetwork.INSTANCE.send(
                                PacketDistributor.PLAYER.with(() -> player),
                                new SyncEyeColorToClient(player.getUUID(), message.eyeColor)
                        );
                    });
                }
            }
        });
        context.setPacketHandled(true);
    }
}