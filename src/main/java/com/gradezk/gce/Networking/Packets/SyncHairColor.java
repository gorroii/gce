package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Networking.GCENetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.awt.Color;
import java.util.function.Supplier;

public class SyncHairColor implements SimplePacket<SyncHairColor> {
    private int hairColor;
    
    public SyncHairColor() {
        // For packet decoding
    }
    
    public SyncHairColor(int hairColor) {
        this.hairColor = hairColor;
    }
    
    @Override
    public void encode(SyncHairColor message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.hairColor);
    }
    
    @Override
    public SyncHairColor decode(FriendlyByteBuf buffer) {
        return new SyncHairColor(buffer.readInt());
    }

    @Override
    public void handle(SyncHairColor message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isServer()) {
                ServerPlayer player = context.getSender();
                if (player != null) {
                    player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                        cap.setHaircolor(new Color(message.hairColor));

                        // Sync back to sender client for live preview
                        GCENetwork.INSTANCE.send(
                                PacketDistributor.PLAYER.with(() -> player),
                                new SyncHairColorToClient(player.getUUID(), message.hairColor)
                        );
                    });
                }
            }
        });
        context.setPacketHandled(true);
    }
}