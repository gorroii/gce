package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.awt.Color;
import java.util.UUID;
import java.util.function.Supplier;

public class SyncHairColorToClient implements SimplePacket<SyncHairColorToClient> {
    private UUID playerUUID;
    private int hairColor;

    public SyncHairColorToClient() {
        // For packet decoding
    }

    public SyncHairColorToClient(UUID playerUUID, int hairColor) {
        this.playerUUID = playerUUID;
        this.hairColor = hairColor;
    }

    @Override
    public void encode(SyncHairColorToClient message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeInt(message.hairColor);
    }

    @Override
    public SyncHairColorToClient decode(FriendlyByteBuf buffer) {
        return new SyncHairColorToClient(buffer.readUUID(), buffer.readInt());
    }

    @Override
    public void handle(SyncHairColorToClient message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isClient()) {
                Minecraft mc = Minecraft.getInstance();

                if (mc.level != null) {
                    var player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                            cap.setHaircolor(new Color(message.hairColor));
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