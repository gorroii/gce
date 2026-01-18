package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class SyncOldHairToClient implements SimplePacket<SyncOldHairToClient> {
    private UUID playerUUID;
    private int oldhair;

    public SyncOldHairToClient() {
        // For packet decoding
    }

    public SyncOldHairToClient(UUID playerUUID, int oldhair) {
        this.playerUUID = playerUUID;
        this.oldhair = oldhair;
    }

    @Override
    public void encode(SyncOldHairToClient message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeInt(message.oldhair);
    }

    @Override
    public SyncOldHairToClient decode(FriendlyByteBuf buffer) {
        return new SyncOldHairToClient(
                buffer.readUUID(),
                buffer.readInt()
        );
    }

    @Override
    public void handle(SyncOldHairToClient message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isClient()) {
                Minecraft mc = Minecraft.getInstance();

                if (mc.level != null) {
                    var player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                            cap.setOldhair(message.oldhair);
                        });
                    }
                }
            }
        });
        context.setPacketHandled(true);
    }
}