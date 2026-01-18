package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Networking.GCENetwork;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.awt.Color;
import java.util.function.Supplier;

public class SyncEditor implements SimplePacket<SyncEditor> {
    private boolean done;
    private int skinColor;
    private int hairColor;
    private int eyeColor;
    private int hair;
    private int tattoo;
    private int oldhair;

    public SyncEditor() {
        // For packet decoding
    }

    public SyncEditor(boolean done, Color skinColor, Color hairColor, Color eyeColor, int hair, int tattoo) {
        this.done = done;
        this.skinColor = skinColor != null ? skinColor.getRGB() : 0xD2A679;
        this.hairColor = hairColor != null ? hairColor.getRGB() : 0;
        this.eyeColor = eyeColor != null ? eyeColor.getRGB() : 0;
        this.hair = hair;
        this.tattoo = tattoo;
        this.oldhair = hair;
    }

    @Override
    public void encode(SyncEditor message, FriendlyByteBuf buffer) {
        buffer.writeBoolean(message.done);
        buffer.writeInt(message.skinColor);
        buffer.writeInt(message.hairColor);
        buffer.writeInt(message.eyeColor);
        buffer.writeInt(message.hair);
        buffer.writeInt(message.tattoo);
        buffer.writeInt(message.oldhair);
    }

    @Override
    public SyncEditor decode(FriendlyByteBuf buffer) {
        SyncEditor packet = new SyncEditor();
        packet.done = buffer.readBoolean();
        packet.skinColor = buffer.readInt();
        packet.hairColor = buffer.readInt();
        packet.eyeColor = buffer.readInt();
        packet.hair = buffer.readInt();
        packet.tattoo = buffer.readInt();
        packet.oldhair = buffer.readInt();
        return packet;
    }

    @Override
    public void handle(SyncEditor message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isServer()) {
                ServerPlayer player = context.getSender();
                if (player != null) {
                    player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                        cap.setDone(message.done);
                        cap.setSkincolor(new Color(message.skinColor));
                        cap.setHaircolor(new Color(message.hairColor));
                        cap.setEyecolor(new Color(message.eyeColor));
                        cap.setHair(message.hair);
                        cap.setTattoo(message.tattoo);
                        cap.setOldhair(message.oldhair);

                        // Sync back to client
                        GCENetwork.INSTANCE.send(
                                PacketDistributor.PLAYER.with(() -> player),
                                new SyncEditorToClient(
                                        player.getUUID(),
                                        message.done,
                                        message.skinColor,
                                        message.hairColor,
                                        message.eyeColor,
                                        message.hair,
                                        message.tattoo
                                )
                        );
                    });
                }
            }
        });
        context.setPacketHandled(true);
    }
}