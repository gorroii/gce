package com.gradezk.gce;

import com.gradezk.gce.Common.Client.Keybinds.Keybindings;
import com.gradezk.gce.Common.Client.Screen.InventoryScreen;
import com.gradezk.gce.Common.Client.Screen.ModMenus;
import com.gradezk.gce.Common.Items.ModItems;
import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Networking.Packets.OpenInventoryPacket;
import com.gradezk.gce.Networking.Packets.TieHairPacket;
import com.mojang.logging.LogUtils;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;

// The value here should match an entry in the META-INF/mods.toml file
@Mod(GCEMOD.MOD_ID)
public class GCEMOD
{
    // Define mod id in a common place for everything to reference
    public static final String MOD_ID = "gce";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();


    public GCEMOD(FMLJavaModLoadingContext context)
    {
        IEventBus bus = context.getModEventBus();
        bus.addListener(this::commonSetup);


        DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> {
            bus.addListener(this::registerKey);
            bus.addListener(this::doClientStuff);
            MinecraftForge.EVENT_BUS.addListener(this::keyPressed);

        });


        ModItems.register(bus);
        ModMenus.CONTAINERS.register(bus);



    }

    private void commonSetup(final FMLCommonSetupEvent event)
    {
        GCENetwork.init();

    }


    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event)
    {

    }

    // You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
    @Mod.EventBusSubscriber(modid = MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static class ClientModEvents
    {

        @SubscribeEvent
        public static void onClientSetup(FMLClientSetupEvent event)
        {


        }
    }
    @OnlyIn(Dist.CLIENT)
    public void doClientStuff(FMLClientSetupEvent event) {
        MenuScreens.register(ModMenus.INVENTORY_MENU.get(), InventoryScreen::new);
    }
    @OnlyIn(Dist.CLIENT)
    public void registerKey(RegisterKeyMappingsEvent event) {
        Keybindings.registerKeys(event);
    }
    @OnlyIn(Dist.CLIENT)
    public void keyPressed(InputEvent.Key event) {
        if (Keybindings.OPEN_INVENTORY.isDown() && event.getAction() == GLFW.GLFW_PRESS) {
            GCENetwork.INSTANCE.sendToServer(new OpenInventoryPacket());
        }
        if (Keybindings.UNDRESS_TOP.isDown() && event.getAction() == GLFW.GLFW_PRESS){

        }
        if (Keybindings.TIE_HAIR.isDown() && event.getAction() == GLFW.GLFW_PRESS){
            // Add client-side cooldown check
            if (!TieHairPacket.isOnCooldown()) {
                GCENetwork.INSTANCE.sendToServer(new TieHairPacket());
            }
        }
    }
}

