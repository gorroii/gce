package org.gradezk.gce.Client.Keybindings;

import net.minecraft.client.KeyMapping;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.gradezk.gce.gcemod;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
@EventBusSubscriber(modid = gcemod.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class Keybindings {

    public static final KeyMapping OPEN_INVENTORY = new KeyMapping("key." + gcemod.MODID + ".open_inventory", GLFW.GLFW_KEY_C, "key." + gcemod.MODID + ".category");

    // Unbound by default: this placeholder has no handler yet. Players can
    // bind it from the controls screen.
    public static final KeyMapping UNDRESS_TOP = new KeyMapping("key." + gcemod.MODID + ".undress_top", GLFW.GLFW_KEY_UNKNOWN, "key." + gcemod.MODID + ".category");

    public static final KeyMapping TIE_HAIR = new KeyMapping("key." + gcemod.MODID + ".tie_hair", GLFW.GLFW_KEY_V, "key." + gcemod.MODID + ".category");

    public static final KeyMapping OPEN_EDITOR = new KeyMapping("key." + gcemod.MODID + ".open_editor", GLFW.GLFW_KEY_P, "key." + gcemod.MODID + ".category");

    @SubscribeEvent
    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(Keybindings.OPEN_INVENTORY);
        event.register(Keybindings.UNDRESS_TOP);
        event.register(Keybindings.TIE_HAIR);
        event.register(Keybindings.OPEN_EDITOR);
    }
}
