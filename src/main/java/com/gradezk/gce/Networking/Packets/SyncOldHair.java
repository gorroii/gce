package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncOldHair implements SimplePacket<SyncOldHair> {
    private int oldhair;

    public SyncOldHair() {
        // For packet decoding
    }

    public SyncOldHair(int oldhair) {
        this.oldhair = oldhair;
    }

    @Override
    public void encode(SyncOldHair message, FriendlyByteBuf buffer) {
        buffer.writeInt(message.oldhair);
    }

    @Override
    public SyncOldHair decode(FriendlyByteBuf buffer) {
        return new SyncOldHair(buffer.readInt());
    }

    @Override
    public void handle(SyncOldHair message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isServer()) {
                ServerPlayer player = context.getSender();
                if (player != null) {
                    player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                        cap.setOldhair(message.oldhair);
                    });
                }
            }
        });
        context.setPacketHandled(true);
    }
}