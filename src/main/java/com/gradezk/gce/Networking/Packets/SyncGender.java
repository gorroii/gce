package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IGenderProvider;
import com.gradezk.gce.Networking.GCENetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public class SyncGender implements SimplePacket<SyncGender> {
    private String gender;
    
    public SyncGender() {
        // For packet decoding
    }
    
    public SyncGender(String gender) {
        this.gender = gender;
    }
    
    @Override
    public void encode(SyncGender message, FriendlyByteBuf buffer) {
        buffer.writeUtf(message.gender);
    }
    
    @Override
    public SyncGender decode(FriendlyByteBuf buffer) {
        return new SyncGender(buffer.readUtf());
    }

    @Override
    public void handle(SyncGender message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {

            if (context.getDirection().getReceptionSide().isServer()) {
                ServerPlayer player = context.getSender();
                if (player != null) {

                    player.getCapability(IGenderProvider.Gender).ifPresent(cap -> {
                        cap.setGender(message.gender);

                        // sync back to client
                        GCENetwork.INSTANCE.send(
                                PacketDistributor.PLAYER.with(() -> player),
                                new SyncGenderToClient(player.getUUID(), message.gender)
                        );
                    });
                }
            }
        });
        context.setPacketHandled(true);
    }
}