package com.gradezk.gce.Common.Events;

import com.gradezk.gce.Common.Caps.Player.IEditor;
import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Common.Caps.Player.IGenderProvider;
import com.gradezk.gce.Common.Client.Keybinds.Keybindings;


import com.gradezk.gce.Common.Client.Screen.CEScreen;
import com.gradezk.gce.GCEMOD;
import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Networking.Packets.OpenInventoryPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import org.lwjgl.glfw.GLFW;

import static com.gradezk.gce.GCEMOD.LOGGER;

@Mod.EventBusSubscriber(
        value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE
)
public class GCEClientEvents {
    @SubscribeEvent
    public static void onPlayerLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        Minecraft mc = Minecraft.getInstance();

        // Schedule the check for 20 ticks (1 second) later
        new java.util.Timer().schedule(new java.util.TimerTask() {
            @Override
            public void run() {
                mc.execute(() -> {
                    LocalPlayer player = mc.player;
                    if (player != null) {
                        player.getCapability(IEditorProvider.Editor).ifPresent(editor -> {
                            boolean done = editor.getDone();

                            if (!done) {
                                mc.setScreen(new CEScreen());
                            }
                        });
                    }
                });
            }
        }, 10); // 1000ms = 1 second delay
    }


}