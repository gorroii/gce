package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class SyncHairTypeToClient implements SimplePacket<SyncHairTypeToClient> {
    private UUID playerUUID;
    private int hairType;

    public SyncHairTypeToClient() {
        // For packet decoding
    }

    public SyncHairTypeToClient(UUID playerUUID, int hairType) {
        this.playerUUID = playerUUID;
        this.hairType = hairType;
    }

    @Override
    public void encode(SyncHairTypeToClient message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeInt(message.hairType);
    }

    @Override
    public SyncHairTypeToClient decode(FriendlyByteBuf buffer) {
        return new SyncHairTypeToClient(buffer.readUUID(), buffer.readInt());
    }

    @Override
    public void handle(SyncHairTypeToClient message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isClient()) {
                Minecraft mc = Minecraft.getInstance();

                if (mc.level != null) {
                    var player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                            cap.setHair(message.hairType);
                        });
                        SkinUtils.ClearCache(player);
                        SkinUtils.clearHairTextureCache();
                    }
                }
            }
        });
        context.setPacketHandled(true);
    }
}