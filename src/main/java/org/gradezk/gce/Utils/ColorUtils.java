package org.gradezk.gce.Utils;

public final class ColorUtils {

    private ColorUtils() {
    }

    /** Formats a 24-bit RGB colour as {@code #RRGGBB}. */
    public static String hex(int rgb) {
        return String.format("#%06X", rgb & 0xFFFFFF);
    }

    /**
     * Converts a 24-bit RGB color to HSV.
     *
     * @return {hue (0..360), saturation (0..1), value (0..1)}
     */
    public static float[] rgbToHsv(int rgb) {
        float r = ((rgb >> 16) & 0xFF) / 255f;
        float g = ((rgb >> 8) & 0xFF) / 255f;
        float b = (rgb & 0xFF) / 255f;

        float max = Math.max(r, Math.max(g, b));
        float min = Math.min(r, Math.min(g, b));
        float d = max - min;

        float h;
        if (d == 0f) {
            h = 0f;
        } else if (max == r) {
            h = ((g - b) / d) % 6f;
        } else if (max == g) {
            h = (b - r) / d + 2f;
        } else {
            h = (r - g) / d + 4f;
        }
        h *= 60f;
        if (h < 0f) h += 360f;

        float s = max == 0f ? 0f : d / max;
        return new float[]{h, s, max};
    }

    /**
     * Converts HSV to a 24-bit RGB color.
     */
    public static int hsvToRgb(float hue, float sat, float val) {
        float h = ((hue % 360f) + 360f) % 360f;
        float c = val * sat;
        float x = c * (1f - Math.abs((h / 60f) % 2f - 1f));
        float m = val - c;

        float r, g, b;
        if (h < 60f) {
            r = c; g = x; b = 0f;
        } else if (h < 120f) {
            r = x; g = c; b = 0f;
        } else if (h < 180f) {
            r = 0f; g = c; b = x;
        } else if (h < 240f) {
            r = 0f; g = x; b = c;
        } else if (h < 300f) {
            r = x; g = 0f; b = c;
        } else {
            r = c; g = 0f; b = x;
        }

        return ((int) ((r + m) * 255f) << 16)
                | ((int) ((g + m) * 255f) << 8)
                | (int) ((b + m) * 255f);
    }
}
