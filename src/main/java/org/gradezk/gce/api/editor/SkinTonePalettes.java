package org.gradezk.gce.api.editor;

import net.minecraft.util.Mth;
import org.gradezk.gce.AttachmentData.IEditor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Extension point for the editor's skin-tone ramp.
 *
 * <p>GCE ships a natural-skin default, but content mods (races, species, …)
 * can register providers that return a different ramp for a given character
 * sheet. Providers are asked in registration order; the first non-null ramp
 * wins. A ramp is just a list of RGB stops (at least two) that the slider and
 * swatches interpolate between, so a race can be blue -> purple -> red with
 * three values without GCE knowing anything about races.</p>
 *
 * <p>The traits map on {@link IEditor} is the intended lookup key, for example
 * {@code data.getTrait("countryrpg:race", "human")}.</p>
 */
public final class SkinTonePalettes {

    /** Natural human tones used when no provider claims the sheet. */
    public static final int[] DEFAULT = {
            0xF8D8B8, 0xF0C8A0, 0xE7B98B, 0xD9A97E, 0xCB9B70,
            0xBC8B5F, 0xA9774A, 0x8F5F38, 0x774A29, 0x59351C
    };

    @FunctionalInterface
    public interface Provider {
        /** Ramp stops for this sheet, or {@code null} to let the next provider answer. */
        @Nullable
        int[] paletteFor(IEditor data);
    }

    private static final List<Provider> PROVIDERS = new CopyOnWriteArrayList<>();

    private SkinTonePalettes() {
    }

    public static void register(Provider provider) {
        PROVIDERS.add(provider);
    }

    /** First registered ramp that applies to the sheet, else {@link #DEFAULT}. */
    public static int[] resolve(IEditor data) {
        for (Provider provider : PROVIDERS) {
            int[] palette = provider.paletteFor(data);
            if (palette != null && palette.length >= 2) {
                return palette;
            }
        }
        return DEFAULT;
    }

    /** Colour at {@code position} (0..1) along the ramp, as a bare RGB value. */
    public static int sample(int[] palette, float position) {
        float clamped = Mth.clamp(position, 0.0F, 1.0F);
        int segments = palette.length - 1;
        float scaled = clamped * segments;
        int index = (int) scaled;
        if (index >= segments) {
            return palette[palette.length - 1] & 0xFFFFFF;
        }
        float t = scaled - index;
        int first = palette[index];
        int second = palette[index + 1];
        int r = Mth.lerpInt(t, (first >> 16) & 0xFF, (second >> 16) & 0xFF);
        int g = Mth.lerpInt(t, (first >> 8) & 0xFF, (second >> 8) & 0xFF);
        int b = Mth.lerpInt(t, first & 0xFF, second & 0xFF);
        return (r << 16) | (g << 8) | b;
    }
}
