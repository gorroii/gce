package com.gradezk.gce.Networking;

import com.gradezk.gce.Networking.Packets.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

public class GCENetwork {
    public static final String PROTOCOL_VERSION = "1";
    public static SimpleChannel INSTANCE;
    private static int nextId = 0;

    public static void init() {
        INSTANCE = NetworkRegistry.ChannelBuilder
                .named(new ResourceLocation("gce", "network"))
                .networkProtocolVersion(() -> PROTOCOL_VERSION)
                .clientAcceptedVersions(PROTOCOL_VERSION::equals)
                .serverAcceptedVersions(PROTOCOL_VERSION::equals)
                .simpleChannel();

        // Register all packets
        register(SyncGender.class, new SyncGender());
        register(SyncGenderToClient.class, new SyncGenderToClient());
        register(SyncEditor.class, new SyncEditor());
        register(SyncEditorDone.class, new SyncEditorDone());
        register(SyncEditorToAllClients.class, new SyncEditorToAllClients());
        register(SyncSkinColor.class, new SyncSkinColor());
        register(SyncSkinColorToClient.class, new SyncSkinColorToClient());
        register(SyncClothesCap.class, new SyncClothesCap());
        register(ClearCachePacket.class, new ClearCachePacket());
        register(OpenInventoryPacket.class, new OpenInventoryPacket());
        register(SyncEyeColor.class, new SyncEyeColor());
        register(SyncEyeColorToClient.class, new SyncEyeColorToClient());
        register(SendStateChangePacket.class, new SendStateChangePacket());
        register(SyncHairColor.class, new SyncHairColor());
        register(SyncHairColorToClient.class, new SyncHairColorToClient());
        register(SyncHairType.class, new SyncHairType());
        register(SyncHairTypeToClient.class, new SyncHairTypeToClient());
        register(SetDonePacket.class, new SetDonePacket());
        register(SyncOldHair.class, new SyncOldHair());
        register(SyncOldHairToClient.class, new SyncOldHairToClient());
        register(SyncHairItemSlotCap.class, new SyncHairItemSlotCap());
        register(SyncHairItemSlotCapToAllClients.class, new SyncHairItemSlotCapToAllClients());
        register(TieHairPacket.class, new TieHairPacket());

    }

    private static <T> void register(Class<T> clazz, SimplePacket<T> message) {
        INSTANCE.registerMessage(
                nextId++,
                clazz,
                message::encode,
                message::decode,
                message::handle
        );
    }
}