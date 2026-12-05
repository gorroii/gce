package org.gradezk.gce.figura.animation;

import java.util.Locale;

public enum Interpolation {
    LINEAR,
    STEP,
    BEZIER,
    CATMULLROM;

    public static Interpolation parse(String value) {
        if (value == null || value.isBlank()) {
            return LINEAR;
        }
        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return LINEAR;
        }
    }
}
