package com.gradezk.gce.Common.Client.Screen.widgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class HueColorSlider extends AbstractSliderButton {
    private ResourceLocation sliderTexture;
    private ResourceLocation backgroundTexture;
    private OnValueChanged callback;

    public interface OnValueChanged {
        void onChanged(int color);
    }

    public HueColorSlider(int x, int y, int width, int height,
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
     * Get the current color based on slider position (hue from 0 to 360 degrees)
     */
    public int getCurrentColor() {
        float hue = (float) value; // 0.0 to 1.0 maps to 0° to 360°
        return hsvToRgb(hue, 1.0f, 1.0f);
    }

    /**
     * Convert HSV to RGB color
     * @param h Hue (0.0 to 1.0)
     * @param s Saturation (0.0 to 1.0)
     * @param v Value/Brightness (0.0 to 1.0)
     * @return RGB color as integer
     */
    private int hsvToRgb(float h, float s, float v) {
        int rgb = java.awt.Color.HSBtoRGB(h, s, v);
        // Remove alpha channel, return just RGB
        return rgb & 0x00FFFFFF;
    }

    /**
     * Set the slider value based on a color (finds closest hue match)
     */
    public void setColorValue(int targetColor) {
        // Convert RGB to HSV to get the hue
        int r = (targetColor >> 16) & 0xFF;
        int g = (targetColor >> 8) & 0xFF;
        int b = targetColor & 0xFF;

        float[] hsv = new float[3];
        java.awt.Color.RGBtoHSB(r, g, b, hsv);

        this.value = hsv[0]; // Set to the hue value
        applyValue();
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

        // Draw rainbow gradient
        drawRainbowGradient(guiGraphics);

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
            // Draw default slider handle (white with gray border)
            guiGraphics.fill(handleX, handleY, handleX + handleWidth, handleY + handleHeight, 0xFFFFFFFF);
            guiGraphics.fill(handleX + 1, handleY + 1, handleX + handleWidth - 1, handleY + handleHeight - 1, 0xFF888888);
        }
    }

    /**
     * Draw a smooth rainbow gradient (red -> yellow -> green -> cyan -> blue -> magenta -> red)
     */
    private void drawRainbowGradient(GuiGraphics guiGraphics) {
        int segments = width;

        for (int i = 0; i < segments; i++) {
            float hue = (float) i / segments;
            int color = hsvToRgb(hue, 1.0f, 1.0f);

            guiGraphics.fill(
                    getX() + i,
                    getY(),
                    getX() + i + 1,
                    getY() + height,
                    0xFF000000 | color // Add alpha channel
            );
        }
    }
}