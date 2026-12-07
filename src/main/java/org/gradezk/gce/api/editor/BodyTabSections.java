package org.gradezk.gce.api.editor;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** Ordered registry of extra {@link BodyTabSection}s. */
public final class BodyTabSections {

    private static final List<BodyTabSection> SECTIONS = new CopyOnWriteArrayList<>();

    private BodyTabSections() {
    }

    public static void register(BodyTabSection section) {
        if (section == null) {
            return;
        }
        for (BodyTabSection existing : SECTIONS) {
            if (existing.id().equals(section.id())) {
                return;
            }
        }
        SECTIONS.add(section);
    }

    public static List<BodyTabSection> sections() {
        return List.copyOf(SECTIONS);
    }

    /** Test/reload helper. */
    public static void clear() {
        SECTIONS.clear();
    }
}
