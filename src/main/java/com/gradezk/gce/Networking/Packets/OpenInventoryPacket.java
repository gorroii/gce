package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Client.Screen.InventoryMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

public class OpenInventoryPacket implements SimplePacket<OpenInventoryPacket> {
    @Override
    public void encode(OpenInventoryPacket var1, FriendlyByteBuf var2) {

    }

    @Override
    public OpenInventoryPacket decode(FriendlyByteBuf var1) {
        return new OpenInventoryPacket();
    }

    @Override
    public void handle(OpenInventoryPacket var1, Supplier<NetworkEvent.Context> var2) {
        var2.get().enqueueWork(() -> {
            ServerPlayer player = var2.get().getSender();
            if (player != null) {
                player.openMenu(new SimpleMenuProvider(
                        (id, inv, p) -> new InventoryMenu(id, inv),
                        Component.literal("Clothes Inventory")));
            }
        });
        var2.get().setPacketHandled(true);
    }
}
