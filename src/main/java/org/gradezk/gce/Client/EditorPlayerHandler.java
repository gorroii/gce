package org.gradezk.gce.Client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import org.gradezk.gce.gcemod;

/**
 * While the character editor is open the local player cannot take damage
 * (integrated server / single player), cannot walk (movement input is
 * zeroed every tick) and is not rendered in the world (third person or
 * from other viewpoints). The editor's own preview render is exempt via
 * {@link EditorLock#isPreviewRendering()}.
 */
@EventBusSubscriber(modid = gcemod.MODID, bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class EditorPlayerHandler {

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        CreationClientGate.clear();
        EditorLock.close();
    }

    @SubscribeEvent
    public static void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!EditorLock.isOpen()) return;
        if (event.getEntity() instanceof LocalPlayer) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onRenderPlayer(RenderPlayerEvent.Pre event) {
        if (!EditorLock.isOpen()) return;
        if (EditorLock.isPreviewRendering()) return;
        if (event.getEntity() == Minecraft.getInstance().player) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Pre event) {
        if (!EditorLock.isOpen()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;

        // A key held while the screen opened keeps its "down" state until released,
        // which would let the player keep walking. Zero the input every tick.
        Input input = mc.player.input;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;

        // Do not let the client-side body fall while the screen covers it.
        mc.player.setNoGravity(true);
        mc.player.setDeltaMovement(0.0, 0.0, 0.0);
        mc.player.setOnGround(true);
    }
}
