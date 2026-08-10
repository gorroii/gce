package org.gradezk.gce;

import com.mojang.logging.LogUtils;
import com.sighs.apricityui.registry.ApricityUIRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.Client.Render.DisplayBarRenderer;
import org.gradezk.gce.Client.Screen.GCEMenus;
import org.gradezk.gce.Init.BlockEntities.ModBlockEntities;
import org.gradezk.gce.Init.Blocks.ModBlocks;
import org.gradezk.gce.Init.Item.GCEItems;
import org.slf4j.Logger;

@Mod(gcemod.MODID)
public class gcemod {

    public static final String MODID = "gce";
    private static final Logger LOGGER = LogUtils.getLogger();

    public gcemod(IEventBus modEventBus) {
        modEventBus.addListener(this::commonSetup);

        ClothesDataComponents.register(modEventBus);

        ModBlocks.BLOCKS.register(modEventBus);
        ModBlockEntities.BLOCK_ENTITIES.register(modEventBus);

        GCEItems.register(modEventBus);
        GCEMenus.register(modEventBus);

        ApricityUIRegistry.scanPackage("org.gradezk.gce.Client.UI");

        modEventBus.addListener(this::onRegisterRenderers);
    }

    private void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModBlockEntities.DISPLAY_BAR.get(), DisplayBarRenderer::new);
    }

    private void commonSetup(final FMLCommonSetupEvent event) {
    }
}