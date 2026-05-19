package org.gradezk.gce.events;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Client.Screen.CharacterEditorScreen;
import org.gradezk.gce.gcemod;
@EventBusSubscriber(
    modid = gcemod.MODID,
    bus   = EventBusSubscriber.Bus.GAME,
    value = Dist.CLIENT
)
public class ClientEvents {

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;

        IEditor editorData = mc.player.getData(
                ClothesDataComponents.PLAYER_EDITOR.get()
        );

        // Only open if the player hasn't finished character creation yet
        if (!editorData.isDone()) {
            CharacterEditorScreen.open(mc.player);
        }
    }
}