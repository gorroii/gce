package org.gradezk.gce.Network.Packets;

import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.gradezk.gce.Utils.SkinUtils;
import org.gradezk.gce.gcemod;

import java.util.UUID;

public record RebuildSkinPacket(UUID uuid) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "rebuild_skin");
    public static final Type<RebuildSkinPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, RebuildSkinPacket> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> buf.writeUUID(packet.uuid()),
                    buf -> new RebuildSkinPacket(buf.readUUID())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(RebuildSkinPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!context.flow().isClientbound()) {
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.level == null) {
                return;
            }
            if (mc.level.getPlayerByUUID(packet.uuid()) != null) {
                SkinUtils.refresh(packet.uuid());
            }
        });
    }
}