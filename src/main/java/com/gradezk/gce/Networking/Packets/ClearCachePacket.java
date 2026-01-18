package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Utils.HairUtils;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class ClearCachePacket implements SimplePacket<ClearCachePacket> {
    private UUID playerUUID;

    public ClearCachePacket() {
        // For decoding
    }

    public ClearCachePacket(UUID playerUUID) {
        this.playerUUID = playerUUID;
    }

    @Override
    public void encode(ClearCachePacket message, FriendlyByteBuf buf) {
        buf.writeUUID(message.playerUUID);
    }

    @Override
    public ClearCachePacket decode(FriendlyByteBuf buf) {
        return new ClearCachePacket(buf.readUUID());
    }

    @Override
    public void handle(ClearCachePacket message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();

        // This packet only makes sense on the client (uses Minecraft.getInstance())
        if (context.getDirection().getReceptionSide().isClient()) {
            context.enqueueWork(() -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) {
                    Player player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        SkinUtils.ClearCache(player);
                        HairUtils.clearHairCache(player);
                    }
                }
            });
        }

        context.setPacketHandled(true);
    }
}