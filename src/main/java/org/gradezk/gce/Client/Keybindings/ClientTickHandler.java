package org.gradezk.gce.Client.Keybindings;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.Client.CreationClientGate;
import org.gradezk.gce.Client.Screen.EditorScreen;
import org.gradezk.gce.Network.Packets.OpenInventoryPacket;
import org.gradezk.gce.figura.client.BoobSizing;
import org.gradezk.gce.gcemod;

@EventBusSubscriber(modid = gcemod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class ClientTickHandler {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();

        CreationClientGate.tick(mc);
        BoobSizing.tick();

        // Make sure we're in-game and no screen is open
        if (mc.player == null || mc.screen != null) return;

        if (Keybindings.OPEN_INVENTORY.consumeClick()) {
            PacketDistributor.sendToServer(new OpenInventoryPacket());
        }

        if (Keybindings.OPEN_EDITOR.consumeClick()) {
            mc.setScreen(new EditorScreen());
        }
    }
}