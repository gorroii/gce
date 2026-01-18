package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Networking.GCENetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public class SyncHairType implements SimplePacket<SyncHairType> {
    private int hairType;
    
    public SyncHairType() {
        // For packet decoding
    }
    
    public SyncHairType(int hairType) {
        this.hairType = hairType;
    }
    
    @Override
    public void encode(SyncHairType message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.hairType);
    }
    
    @Override
    public SyncHairType decode(FriendlyByteBuf buffer) {
        return new SyncHairType(buffer.readInt());
    }

    @Override
    public void handle(SyncHairType message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isServer()) {
                ServerPlayer player = context.getSender();
                if (player != null) {
                    player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                        cap.setHair(message.hairType);

                        // Sync back to sender client for live preview
                        GCENetwork.INSTANCE.send(
                                PacketDistributor.PLAYER.with(() -> player),
                                new SyncHairTypeToClient(player.getUUID(), message.hairType)
                        );
                    });
                }
            }
        });
        context.setPacketHandled(true);
    }
}