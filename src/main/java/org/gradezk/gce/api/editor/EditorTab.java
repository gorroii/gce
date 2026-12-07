package org.gradezk.gce.api.editor;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.AttachmentData.IEditor;

import java.util.List;

/**
 * One step of the character editor. Tabs are contributed through
 * {@link RegisterEditorTabsEvent}, so other mods can add their own screens
 * without touching the editor itself. Built-in tabs (body, hair, tattoos) use
 * the same API.
 */
public interface EditorTab {

    /** Stable id; also used for ordering and duplicate detection. */
    ResourceLocation id();

    Component title();

    /** Icon shown in the top bar / rail. Supplied as a texture by the artist. */
    ResourceLocation icon();

    /** Lower values come first. */
    default int order() {
        return 1000;
    }

    /** Builds the options shown in the right-hand panel. */
    UIElement buildOptions(EditorTabContext context);

    /** Optional lines shown in the summary card. */
    default List<Component> summary(IEditor data) {
        return List.of();
    }

    /** Short subtitle shown under the right panel heading. */
    default Component description() {
        return Component.empty();
    }

    /**
     * Whether this step applies to the current character sheet. Hidden tabs
     * stay registered but are removed from the rail; the editor switches away
     * automatically when a change makes the active tab inapplicable.
     */
    default boolean visible(IEditor data) {
        return true;
    }

    /** Drives the check mark in the left rail. */
    default boolean isComplete(IEditor data) {
        return true;
    }

    /** Called whenever the working data changes; refresh your own widgets here. */
    default void refresh(IEditor data) {
    }
}
