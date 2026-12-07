package org.gradezk.gce.api.editor;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.AttachmentData.IEditor;

/**
 * A block of options contributed to GCE's built-in BODY tab. Content mods use
 * this for race/species presentation that belongs with the body, such as a
 * horn selector.
 */
public interface BodyTabSection {

    ResourceLocation id();

    /** Builds the section UI. Called once when the editor opens. */
    UIElement build(EditorTabContext context);

    /** Called whenever the character sheet changes; rebuild/update your widgets here. */
    default void refresh(IEditor data) {
    }
}
