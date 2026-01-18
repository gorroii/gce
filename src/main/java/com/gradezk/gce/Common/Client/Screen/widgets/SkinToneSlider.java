package com.gradezk.gce.Common.Client.Screen.widgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class SkinToneSlider extends AbstractSliderButton {
    // 8 popular human skin tones from video games (light to dark)
    private static final int[] SKIN_TONES = {
        0xFFFFE0D0, // Pale/Light
        0xFFF5D7B8, // Fair
        0xFFEAC9A0, // Light Medium
        0xFFDEAD7A, // Medium
        0xFFC68E5C, // Tan
        0xFFA67450, // Bronze
        0xFF8B5A3C, // Deep Brown
        0xFF6E4428  // Dark Brown
    };

    private ResourceLocation sliderTexture;
    private ResourceLocation backgroundTexture;
    private OnValueChanged callback;

    public interface OnValueChanged {
        void onChanged(int color);
    }

    public SkinToneSlider(int x, int y, int width, int height,
                          ResourceLocation sliderTexture,
                          ResourceLocation backgroundTexture,
                          OnValueChanged callback) {
        super(x, y, width, height, Component.empty(), 0.0);
        this.sliderTexture = sliderTexture;
        this.backgroundTexture = backgroundTexture;
        this.callback = callback;
    }

    @Override
    protected void updateMessage() {
        // No text message needed
    }

    @Override
    protected void applyValue() {
        if (callback != null) {
            callback.onChanged(getCurrentColor());
        }
    }

    /**
     * Get the current interpolated skin color based on slider position
     */
    public int getCurrentColor() {
        // Map value (0.0 to 1.0) to color array
        double position = value * (SKIN_TONES.length - 1);
        int index = (int) position;
        double fraction = position - index;

        // Handle edge case
        if (index >= SKIN_TONES.length - 1) {
            return SKIN_TONES[SKIN_TONES.length - 1];
        }

        // Interpolate between two adjacent colors
        int color1 = SKIN_TONES[index];
        int color2 = SKIN_TONES[index + 1];

        return interpolateColor(color1, color2, fraction);
    }

    /**
     * Interpolate between two ARGB colors
     */
    private int interpolateColor(int color1, int color2, double fraction) {
        int a1 = (color1 >> 24) & 0xFF;
        int r1 = (color1 >> 16) & 0xFF;
        int g1 = (color1 >> 8) & 0xFF;
        int b1 = color1 & 0xFF;

        int a2 = (color2 >> 24) & 0xFF;
        int r2 = (color2 >> 16) & 0xFF;
        int g2 = (color2 >> 8) & 0xFF;
        int b2 = color2 & 0xFF;

        int a = (int) (a1 + (a2 - a1) * fraction);
        int r = (int) (r1 + (r2 - r1) * fraction);
        int g = (int) (g1 + (g2 - g1) * fraction);
        int b = (int) (b1 + (b2 - b1) * fraction);

        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Draw background texture if provided
        if (backgroundTexture != null) {
            guiGraphics.blit(
                backgroundTexture,
                getX(),
                getY(),
                0,
                0,
                width,
                height,
                width,
                height
            );
        }

        // Draw gradient of skin tones
        drawSkinToneGradient(guiGraphics);

        // Draw slider handle
        int handleX = getX() + (int)(value * (width - 8));
        int handleY = getY();
        int handleWidth = 8;
        int handleHeight = height;

        if (sliderTexture != null) {
            // Draw custom slider texture
            guiGraphics.blit(
                sliderTexture,
                handleX,
                handleY,
                0,
                0,
                handleWidth,
                handleHeight,
                handleWidth,
                handleHeight
            );
        } else {
            // Draw default slider handle
            guiGraphics.fill(handleX, handleY, handleX + handleWidth, handleY + handleHeight, 0xFFFFFFFF);
            guiGraphics.fill(handleX + 1, handleY + 1, handleX + handleWidth - 1, handleY + handleHeight - 1, 0xFF888888);
        }
    }

    /**
     * Draw a smooth gradient showing all skin tones
     */
    private void drawSkinToneGradient(GuiGraphics guiGraphics) {
        int segments = width;

        for (int i = 0; i < segments; i++) {
            double position = (double) i / segments;
            int color = getColorAtPosition(position);

            guiGraphics.fill(
                getX() + i,
                getY(),
                getX() + i + 1,
                getY() + height,
                color
            );
        }
    }

    /**
     * Get color at a specific position (0.0 to 1.0) along the gradient
     */
    private int getColorAtPosition(double position) {
        double scaledPos = position * (SKIN_TONES.length - 1);
        int index = (int) scaledPos;
        double fraction = scaledPos - index;

        if (index >= SKIN_TONES.length - 1) {
            return SKIN_TONES[SKIN_TONES.length - 1];
        }

        return interpolateColor(SKIN_TONES[index], SKIN_TONES[index + 1], fraction);
    }

    /**
     * Set the slider value based on a color (finds closest match)
     */
    public void setColorValue(int targetColor) {
        // Find the closest skin tone
        int closestIndex = 0;
        double minDistance = Double.MAX_VALUE;

        for (int i = 0; i < SKIN_TONES.length; i++) {
            double distance = colorDistance(targetColor, SKIN_TONES[i]);
            if (distance < minDistance) {
                minDistance = distance;
                closestIndex = i;
            }
        }

        this.value = (double) closestIndex / (SKIN_TONES.length - 1);
        applyValue();
    }

    /**
     * Calculate distance between two colors in RGB space
     */
    private double colorDistance(int color1, int color2) {
        int r1 = (color1 >> 16) & 0xFF;
        int g1 = (color1 >> 8) & 0xFF;
        int b1 = color1 & 0xFF;

        int r2 = (color2 >> 16) & 0xFF;
        int g2 = (color2 >> 8) & 0xFF;
        int b2 = color2 & 0xFF;

        int dr = r1 - r2;
        int dg = g1 - g2;
        int db = b1 - b2;

        return Math.sqrt(dr * dr + dg * dg + db * db);
    }
}