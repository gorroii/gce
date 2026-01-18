package com.gradezk.gce.Networking.Packets;


import com.gradezk.gce.Common.Caps.Player.HairItemSlotProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

public class SyncHairItemSlotCapToAllClients implements SimplePacket<SyncHairItemSlotCapToAllClients> {
    private UUID playerUUID;
    private CompoundTag data;

    public SyncHairItemSlotCapToAllClients() {
        // For packet decoding
    }

    public SyncHairItemSlotCapToAllClients(UUID playerUUID, CompoundTag data) {
        this.playerUUID = playerUUID;
        this.data = data;
    }

    @Override
    public void encode(SyncHairItemSlotCapToAllClients message, FriendlyByteBuf buffer) {
        buffer.writeUUID(message.playerUUID);
        buffer.writeNbt(message.data);
    }

    @Override
    public SyncHairItemSlotCapToAllClients decode(FriendlyByteBuf buffer) {
        UUID uuid = buffer.readUUID();
        CompoundTag data = buffer.readNbt();
        return new SyncHairItemSlotCapToAllClients(uuid, data);
    }

    @Override
    public void handle(SyncHairItemSlotCapToAllClients message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();
        context.enqueueWork(() -> {
            if (context.getDirection().getReceptionSide().isClient()) {
                Minecraft mc = Minecraft.getInstance();

                if (mc.level != null) {
                    var player = mc.level.getPlayerByUUID(message.playerUUID);
                    if (player != null) {
                        player.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY).ifPresent(cap -> {
                            cap.readNBT(message.data);
                        });
                    }
                }
            }
        });
        context.setPacketHandled(true);
    }
}