package org.gradezk.gce.Client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.gradezk.gce.Client.Render.ItemOutlineRenderType;
import org.gradezk.gce.Client.Screen.GCEMenus;
import org.gradezk.gce.Client.Screen.InventoryScreen;
import org.gradezk.gce.Client.UI.editor.tabs.BodyTab;
import org.gradezk.gce.Client.UI.editor.tabs.HairTab;
import org.gradezk.gce.Client.UI.editor.tabs.RaceTab;
import org.gradezk.gce.Client.UI.editor.tabs.TattooTab;
import org.gradezk.gce.api.editor.EditorTabRegistry;
import org.gradezk.gce.api.editor.RegisterEditorTabsEvent;
import org.gradezk.gce.gcemod;

import java.io.IOException;

@EventBusSubscriber(modid = gcemod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class GCEClientSetup {

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        // Built-ins first, then let other mods add or reorder their own steps.
        EditorTabRegistry.register(new RaceTab());
        EditorTabRegistry.register(new BodyTab());
        EditorTabRegistry.register(new HairTab());
        EditorTabRegistry.register(new TattooTab());
        NeoForge.EVENT_BUS.post(new RegisterEditorTabsEvent());
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(
                GCEMenus.INVENTORY_MENU.get(),
                InventoryScreen::new
        );
    }

    @SubscribeEvent
    public static void registerShaders(RegisterShadersEvent event) {
        try {
            ShaderInstance silhouette = new ShaderInstance(
                    event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "gce_item_silhouette"),
                    DefaultVertexFormat.NEW_ENTITY);
            event.registerShader(silhouette, ItemOutlineRenderType::initSilhouette);

            ShaderInstance glow = new ShaderInstance(
                    event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "gce_item_glow"),
                    DefaultVertexFormat.POSITION_COLOR);
            event.registerShader(glow, ItemOutlineRenderType::initGlow);
        } catch (IOException e) {
            throw new RuntimeException("Failed to load gce item glow shaders", e);
        }
    }
}