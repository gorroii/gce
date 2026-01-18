package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.IGenderProvider;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class SyncGenderToClient implements SimplePacket<SyncGenderToClient> {
    private String gender;
    private UUID playerUUID;

    public SyncGenderToClient() {
        // For packet decoding
    }

    public SyncGenderToClient(UUID playerUUID, String gender) {
        this.playerUUID = playerUUID;
        this.gender = gender;
    }

    @Override
    public void encode(SyncGenderToClient message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeUtf(message.gender);
    }

    @Override
    public SyncGenderToClient decode(FriendlyByteBuf buffer) {
        return new SyncGenderToClient(buffer.readUUID(), buffer.readUtf());
    }

    @Override
    public void handle(SyncGenderToClient message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {

            if (context.getDirection().getReceptionSide().isClient()) {
                Minecraft mc = Minecraft.getInstance();

                if (mc.level != null) {
                    var player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        player.getCapability(IGenderProvider.Gender).ifPresent(cap -> {
                            cap.setGender(message.gender);
                        });
                        SkinUtils.ClearCache(player);
                    }
                }
            }
        });
        context.setPacketHandled(true);
    }
}