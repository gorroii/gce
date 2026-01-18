package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.ClothesProvider;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class SyncClothesCap implements SimplePacket<SyncClothesCap> {
    private CompoundTag data;
    private int entityId;

    public SyncClothesCap() {
        // For decoding
    }

    public SyncClothesCap(CompoundTag data, int entityId) {
        this.data = data;
        this.entityId = entityId;
    }

    @Override
    public void encode(SyncClothesCap message, FriendlyByteBuf buf) {
        buf.writeNbt(message.data);
        buf.writeInt(message.entityId);
    }

    @Override
    public SyncClothesCap decode(FriendlyByteBuf buf) {
        CompoundTag tag = buf.readNbt();
        int id = buf.readInt();
        return new SyncClothesCap(tag, id);
    }

    @Override
    public void handle(SyncClothesCap message, Supplier<NetworkEvent.Context> contextSupplier) {
        NetworkEvent.Context context = contextSupplier.get();

        // This packet is meant for the CLIENT only (as it uses Minecraft.getInstance())
        if (context.getDirection().getReceptionSide().isClient()) {
            context.enqueueWork(() -> {
                Minecraft mc = Minecraft.getInstance();
                if (mc.level != null) {
                    Entity entity = mc.level.getEntity(message.entityId);
                    if (entity instanceof Player player) {
                        player.getCapability(ClothesProvider.CLOTHES_INVENTORY).ifPresent(cap -> {
                            cap.readNBT(message.data);
                        });
                        SkinUtils.ClearCache(player);
                    }
                }
            });
        }

        context.setPacketHandled(true);
    }
}