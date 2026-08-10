package org.gradezk.gce.AttachmentData;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.gradezk.gce.gcemod;

import java.util.function.Supplier;

public class ClothesDataComponents {
    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, gcemod.MODID);

    public static final Supplier<AttachmentType<PlayerClothingData>> PLAYER_CLOTHING =
            ATTACHMENTS.register("player_clothing", () ->
                    AttachmentType.builder(() -> PlayerClothingData.EMPTY)
                            .serialize(PlayerClothingData.CODEC)
                            .build()
            );

    public static final Supplier<AttachmentType<IEditor>> PLAYER_EDITOR =
            ATTACHMENTS.register("player_editor", () ->
                    AttachmentType.builder(() -> IEditor.DEFAULT)
                            .serialize(IEditor.CODEC)
                            .build()
            );

    // Attachment for clothing physics data

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
    }
}