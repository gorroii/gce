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

public class SyncEditorToClient implements SimplePacket<SyncEditorToClient> {
    private UUID playerUUID;
    private boolean done;
    private int skinColor;
    private int hairColor;
    private int eyeColor;
    private int hair;
    private int tattoo;
    private int oldhair;

    public SyncEditorToClient() {
        // For packet decoding
    }

    public SyncEditorToClient(UUID playerUUID, boolean done, int skinColor, int hairColor, int eyeColor, int hair, int tattoo) {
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
    public void encode(SyncEditorToClient message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeBoolean(message.done);
        buffer.writeInt(message.skinColor);
        buffer.writeInt(message.hairColor);
        buffer.writeInt(message.eyeColor);
        buffer.writeInt(message.hair);
        buffer.writeInt(message.tattoo);
        buffer.writeInt(message.oldhair);
    }

    @Override
    public SyncEditorToClient decode(FriendlyByteBuf buffer) {
        return new SyncEditorToClient(
                buffer.readUUID(),
                buffer.readBoolean(),
                buffer.readInt(),
                buffer.readInt(),
                buffer.readInt(),
                buffer.readInt(),
                buffer.readInt()
        );
    }

    @Override
    public void handle(SyncEditorToClient message, Supplier<NetworkEvent.Context> contextSupplier) {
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
                            cap.setOldhair(message.hair);
                        });
                        SkinUtils.ClearCache(player);
                        HairUtils.clearHairCache(player);
                    }
                }
            }
        });
        context.setPacketHandled(true);
    }
}
