package org.gradezk.gce.api.editor;

import net.neoforged.bus.api.Event;

/**
 * Fired once on the game bus during client setup. Subscribe on
 * {@code NeoForge.EVENT_BUS} and call {@link #register(EditorTab)} to add a
 * tab. Built-in tabs are registered before the event is fired.
 */
public class RegisterEditorTabsEvent extends Event {

    public void register(EditorTab tab) {
        EditorTabRegistry.register(tab);
    }
}
