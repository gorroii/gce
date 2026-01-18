package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.HairItemSlotProvider;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncHairItemSlotCap implements SimplePacket<SyncHairItemSlotCap> {
    private CompoundTag data;
    private int entityId;

    public SyncHairItemSlotCap() {
        // For decoding
    }

    public SyncHairItemSlotCap(CompoundTag data, int entityId) {
        this.data = data;
        this.entityId = entityId;
    }

    @Override
    public void encode(SyncHairItemSlotCap message, FriendlyByteBuf buf) {
        buf.writeNbt(message.data);
        buf.writeInt(message.entityId);
    }

    @Override
    public SyncHairItemSlotCap decode(FriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        int id = buf.readInt();
        return new SyncHairItemSlotCap(tag, id);
    }

    @Override
    public void handle(SyncHairItemSlotCap message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();

        // This packet is meant for the CLIENT only
        if (context.getDirection().getReceptionSide().isClient()) {
            context.enqueueWork(() -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) {
                    Entity entity = mc.level.getEntity(message.entityId);
                    if (entity instanceof Player player) {
                        player.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY).ifPresent(cap -> {
                            cap.readNBT(message.data);
                        });
                    }
                }
            });
        }

        context.setPacketHandled(true);
    }
}