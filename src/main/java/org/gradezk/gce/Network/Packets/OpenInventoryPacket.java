package org.gradezk.gce.Network.Packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.gradezk.gce.Client.Screen.InventoryMenu;
import org.gradezk.gce.gcemod;

public record OpenInventoryPacket() implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "open_inventory");
    public static final Type<OpenInventoryPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, OpenInventoryPacket> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> { /* no data */ },
                    buf -> new OpenInventoryPacket()
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(OpenInventoryPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer serverPlayer) {
                serverPlayer.openMenu(new SimpleMenuProvider(
                        (containerId, playerInventory, player) ->
                                new InventoryMenu(containerId, playerInventory),
                        Component.translatable("menu." + gcemod.MODID + ".inventory")
                ));
            }
        });
    }
}