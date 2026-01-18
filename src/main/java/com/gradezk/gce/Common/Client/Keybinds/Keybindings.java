package com.gradezk.gce.Common.Client.Keybinds;

import com.gradezk.gce.GCEMOD;
import net.minecraft.client.KeyMapping;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@OnlyIn(Dist.CLIENT)
public class Keybindings {

    public static final KeyMapping OPEN_INVENTORY = new KeyMapping("key." + GCEMOD.MOD_ID + ".open_inventory", GLFW.GLFW_KEY_C, "key." + GCEMOD.MOD_ID + ".category");

    public static final KeyMapping UNDRESS_TOP = new KeyMapping("key." + GCEMOD.MOD_ID + ".undress_top", GLFW.GLFW_KEY_G, "key." + GCEMOD.MOD_ID + ".category");

    public static final KeyMapping TIE_HAIR = new KeyMapping("key." + GCEMOD.MOD_ID + ".tie_hair", GLFW.GLFW_KEY_V, "key." + GCEMOD.MOD_ID + ".category");

    public static void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(Keybindings.OPEN_INVENTORY);
        event.register(Keybindings.UNDRESS_TOP);
        event.register(Keybindings.TIE_HAIR);
    }
}