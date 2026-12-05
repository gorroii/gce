package org.gradezk.gce.Client;

import net.minecraft.client.Minecraft;
import org.gradezk.gce.Client.Screen.EditorScreen;

/**
 * Client-side hand-off between the server's "start creation" packet and the
 * actual editor screen. The packet arrives while the client is still loading
 * into the world, so we defer opening until the loading screen is gone.
 */
public final class CreationClientGate {

    private static volatile boolean pending;

    private CreationClientGate() {
    }

    public static void requestOpen() {
        pending = true;
    }

    public static void clear() {
        pending = false;
    }

    public static boolean isPending() {
        return pending;
    }

    /** Called every client tick before normal key handling. */
    public static void tick(Minecraft mc) {
        if (!pending) {
            return;
        }
        if (mc.player == null || mc.screen != null) {
            return;
        }
        pending = false;
        mc.setScreen(new EditorScreen(true));
    }
}
