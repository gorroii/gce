package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.awt.*;
import java.util.UUID;
import java.util.function.Supplier;

public class SetDonePacket implements SimplePacket<SetDonePacket> {
    private UUID playerUUID;
    private int hairColor;

    public SetDonePacket() {
        // For packet decoding
    }

    public SetDonePacket(UUID playerUUID, int hairColor) {
        this.playerUUID = playerUUID;
        this.hairColor = hairColor;
    }

    @Override
    public void encode(SetDonePacket message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeInt(message.hairColor);
    }

    @Override
    public SetDonePacket decode(FriendlyByteBuf buffer) {
        return new SetDonePacket(buffer.readUUID(), buffer.readInt());
    }

    @Override
    public void handle(SetDonePacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isClient()) {
                Minecraft mc = Minecraft.getInstance();

                if (mc.level != null) {
                    var player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                            cap.setDone(true);
                        });

                    }
                }
            }
        });
        context.setPacketHandled(true);
    }
}