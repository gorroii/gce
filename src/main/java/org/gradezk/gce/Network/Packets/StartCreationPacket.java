package org.gradezk.gce.Network.Packets;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import org.gradezk.gce.Client.CreationClientGate;
import org.gradezk.gce.gcemod;

/**
 * Tells the client that this player still has to finish character creation.
 * The client waits until it is fully in the world, then opens the editor in
 * creation mode. No payload: the state comes from the server-side editor data.
 */
public record StartCreationPacket() implements CustomPacketPayload {

    public static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "start_creation");
    public static final Type<StartCreationPacket> TYPE = new Type<>(ID);

    public static final StreamCodec<RegistryFriendlyByteBuf, StartCreationPacket> STREAM_CODEC =
            StreamCodec.of(
                    (buf, packet) -> { /* no data */ },
                    buf -> new StartCreationPacket()
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void handle(StartCreationPacket packet, IPayloadContext context) {
        context.enqueueWork(CreationClientGate::requestOpen);
    }
}
