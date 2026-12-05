package org.gradezk.gce.Network;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import org.gradezk.gce.Network.Packets.*;
import org.gradezk.gce.gcemod;

@EventBusSubscriber(modid = gcemod.MODID, bus = EventBusSubscriber.Bus.MOD)
public class GCENetwork {

    @SubscribeEvent
    public static void onRegisterPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(gcemod.MODID);

        registrar.playToClient(
                SyncClothingPacket.TYPE,
                SyncClothingPacket.STREAM_CODEC,
                SyncClothingPacket::handle
        );
        registrar.playToClient(
                SyncEditorPacket.TYPE,
                SyncEditorPacket.STREAM_CODEC,
                SyncEditorPacket::handle
        );
        registrar.playToClient(
                RebuildSkinPacket.TYPE,
                RebuildSkinPacket.STREAM_CODEC,
                RebuildSkinPacket::handle
        );
        registrar.playToClient(
                StartCreationPacket.TYPE,
                StartCreationPacket.STREAM_CODEC,
                StartCreationPacket::handle
        );
        registrar.playToServer(
                OpenInventoryPacket.TYPE,
                OpenInventoryPacket.STREAM_CODEC,
                OpenInventoryPacket::handle
        );
        registrar.playToServer(
                UpdateEditorPacket.TYPE,
                UpdateEditorPacket.STREAM_CODEC,
                UpdateEditorPacket::handle
        );
    }
}