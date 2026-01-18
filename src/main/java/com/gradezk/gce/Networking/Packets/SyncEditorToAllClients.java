package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Utils.HairUtils;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.awt.Color;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * This packet syncs editor data to ALL clients
 * Used when player presses "Done" button
 */
public class SyncEditorToAllClients implements SimplePacket<SyncEditorToAllClients> {
    private UUID playerUUID;
    private boolean done;
    private int skinColor;
    private int hairColor;
    private int eyeColor;
    private int hair;
    private int tattoo;
    private int oldhair;

    public SyncEditorToAllClients() {
        // For packet decoding
    }

    public SyncEditorToAllClients(UUID playerUUID, boolean done, int skinColor, int hairColor, int eyeColor, int hair, int tattoo) {
        this.playerUUID = playerUUID;
        this.done = done;
        this.skinColor = skinColor;
        this.hairColor = hairColor;
        this.eyeColor = eyeColor;
        this.hair = hair;
        this.tattoo = tattoo;
        this.oldhair = hair;
    }

    @Override
    public void encode(SyncEditorToAllClients message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeBoolean(message.done);
        buffer.writeInt(message.skinColor);
        buffer.writeInt(message.hairColor);
        buffer.writeInt(message.eyeColor);
        buffer.writeInt(message.hair);
        buffer.writeInt(message.tattoo);
    }

    @Override
    public SyncEditorToAllClients decode(FriendlyByteBuf buffer) {
        UUID uuid = buffer.readUUID();
        boolean done = buffer.readBoolean();
        int skinColor = buffer.readInt();
        int hairColor = buffer.readInt();
        int eyeColor = buffer.readInt();
        int hair = buffer.readInt();
        int tattoo = buffer.readInt();

        SyncEditorToAllClients packet = new SyncEditorToAllClients(
                uuid, done, skinColor, hairColor, eyeColor, hair, tattoo
        );
        packet.oldhair = hair;  // Set oldhair to hair since it's not encoded
        return packet;
    }

    @Override
    public void handle(SyncEditorToAllClients message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isClient()) {
                Minecraft mc = Minecraft.getInstance();

                if (mc.level != null) {
                    var player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                            cap.setDone(message.done);
                            cap.setSkincolor(new Color(message.skinColor));
                            cap.setHaircolor(new Color(message.hairColor));
                            cap.setEyecolor(new Color(message.eyeColor));
                            cap.setHair(message.hair);
                            cap.setTattoo(message.tattoo);
                            cap.setOldhair(message.oldhair);
                        });
                        // Clear cache so changes are visible immediately
                        SkinUtils.ClearCache(player);
                        HairUtils.clearHairCache(player);
                    }
                }
            }
        });
        context.setPacketHandled(true);
    }
}