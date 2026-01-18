package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Networking.GCENetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.awt.Color;
import java.util.function.Supplier;

public class SyncSkinColor implements SimplePacket<SyncSkinColor> {
    private int skinColor;
    
    public SyncSkinColor() {
        // For packet decoding
    }
    
    public SyncSkinColor(int skinColor) {
        this.skinColor = skinColor;
    }
    
    @Override
    public void encode(SyncSkinColor message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.skinColor);
    }
    
    @Override
    public SyncSkinColor decode(FriendlyByteBuf buffer) {
        return new SyncSkinColor(buffer.readInt());
    }

    @Override
    public void handle(SyncSkinColor message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isServer()) {
                ServerPlayer player = context.getSender();
                if (player != null) {
                    player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                        cap.setSkincolor(new Color(message.skinColor));

                        // Sync back ONLY to the sender client (for live preview)
                        GCENetwork.INSTANCE.send(
                                PacketDistributor.PLAYER.with(() -> player),
                                new SyncSkinColorToClient(player.getUUID(), message.skinColor)
                        );
                    });
                }
            }
        });
        context.setPacketHandled(true);
    }
}