package org.gradezk.gce.api.editor;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Ordered registry of editor tabs. Registration is meant to happen during
 * {@link RegisterEditorTabsEvent}; reading is safe from the render thread.
 */
public final class EditorTabRegistry {

    private static final List<EditorTab> TABS = new CopyOnWriteArrayList<>();

    private EditorTabRegistry() {
    }

    public static void register(EditorTab tab) {
        for (EditorTab existing : TABS) {
            if (existing.id().equals(tab.id())) {
                return;
            }
        }
        TABS.add(tab);
    }

    public static List<EditorTab> tabs() {
        List<EditorTab> sorted = new ArrayList<>(TABS);
        sorted.sort(Comparator.comparingInt(EditorTab::order)
                .thenComparing(tab -> tab.id().toString()));
        return sorted;
    }

    public static boolean isEmpty() {
        return TABS.isEmpty();
    }

    /** Test/reload helper. */
    public static void clear() {
        TABS.clear();
    }
}
