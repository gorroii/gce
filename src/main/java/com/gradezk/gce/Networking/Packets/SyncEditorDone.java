package com.gradezk.gce.Networking.Packets;


import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Common.Caps.Player.IGenderProvider;
import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Utils.EditorPacketUtil;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

/**
 * Packet sent when player clicks "Done" button in editor
 * This syncs the complete editor state to ALL clients
 */
public class SyncEditorDone implements SimplePacket<SyncEditorDone> {
    
    public SyncEditorDone() {
        // For packet decoding
    }
    
    @Override
    public void encode(SyncEditorDone message, FriendlyByteBuf buffer) {
        // No data needed - we just need to trigger the sync
    }
    
    @Override
    public SyncEditorDone decode(FriendlyByteBuf buffer) {
        return new SyncEditorDone();
    }

    @Override
    public void handle(SyncEditorDone message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isServer()) {
                ServerPlayer player = context.getSender();
                if (player != null) {
                    // Use utility to sync to all clients
                    player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                        cap.setDone(true);
                        GCENetwork.INSTANCE.send(
                                PacketDistributor.PLAYER.with(() -> player),
                                new SetDonePacket(player.getUUID(), 123)
                        );


                    });
                    EditorPacketUtil.syncEditorToAllClients(player);

                }
            }
        });
        context.setPacketHandled(true);
    }
}