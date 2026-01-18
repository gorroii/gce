package com.gradezk.gce.Common.Client.Screen.widgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

public class RGBColorSlider extends AbstractWidget {
    private static final int SLIDER_HEIGHT = 15;
    private static final int SPACING = 5;
    private static final int HANDLE_WIDTH = 8;
    
    private ResourceLocation sliderTexture;
    private ResourceLocation backgroundTexture;
    private OnValueChanged callback;
    
    private int redValue = 255;
    private int greenValue = 255;
    private int blueValue = 255;
    
    private int draggedSlider = -1; // -1 = none, 0 = red, 1 = green, 2 = blue
    
    public interface OnValueChanged {
        void onChanged(int color);
    }
    
    public RGBColorSlider(int x, int y, int width,
                          ResourceLocation sliderTexture,
                          ResourceLocation backgroundTexture,
                          OnValueChanged callback) {
        super(x, y, width, (SLIDER_HEIGHT * 3) + (SPACING * 2), Component.empty());
        this.sliderTexture = sliderTexture;
        this.backgroundTexture = backgroundTexture;
        this.callback = callback;
    }
    
    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        int y = getY();
        
        // Red slider
        renderSlider(guiGraphics, y, 0xFF0000, redValue, 0);
        y += SLIDER_HEIGHT + SPACING;
        
        // Green slider
        renderSlider(guiGraphics, y, 0x00FF00, greenValue, 1);
        y += SLIDER_HEIGHT + SPACING;
        
        // Blue slider
        renderSlider(guiGraphics, y, 0x0000FF, blueValue, 2);
        
        // Color preview box (on the right side)
        int previewSize = height;
        int previewX = getX() + width + 10;
        int currentColor = getCurrentColor();
        
        // Border
        guiGraphics.fill(previewX - 1, getY() - 1, 
                        previewX + previewSize + 1, getY() + height + 1, 
                        0xFF000000);
        // Fill
        guiGraphics.fill(previewX, getY(), 
                        previewX + previewSize, getY() + height, 
                        0xFF000000 | currentColor);
    }
    
    private void renderSlider(GuiGraphics guiGraphics, int y, int baseColor, int value, int sliderIndex) {
        int x = getX();
        
        // Draw background gradient
        if (backgroundTexture != null) {
            guiGraphics.blit(backgroundTexture, x, y, 0, 0, width, SLIDER_HEIGHT, width, SLIDER_HEIGHT);
        }
        
        // Draw color gradient (black to full color)
        int segments = width;
        for (int i = 0; i < segments; i++) {
            float intensity = (float) i / segments;
            int color = interpolateColor(0xFF000000, 0xFF000000 | baseColor, intensity);
            guiGraphics.fill(x + i, y, x + i + 1, y + SLIDER_HEIGHT, color);
        }
        
        // Draw slider handle
        int handleX = x + (int)((value / 255.0) * (width - HANDLE_WIDTH));
        
        if (sliderTexture != null) {
            guiGraphics.blit(sliderTexture, handleX, y, 0, 0, 
                           HANDLE_WIDTH, SLIDER_HEIGHT, HANDLE_WIDTH, SLIDER_HEIGHT);
        } else {
            // Default handle
            guiGraphics.fill(handleX, y, handleX + HANDLE_WIDTH, y + SLIDER_HEIGHT, 0xFFFFFFFF);
            guiGraphics.fill(handleX + 1, y + 1, handleX + HANDLE_WIDTH - 1, y + SLIDER_HEIGHT - 1, 0xFF888888);
        }
    }
    
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.active || !this.visible) {
            return false;
        }
        
        if (button == 0 && isValidClickButton(button)) {
            if (isMouseOverSlider(mouseX, mouseY, 0)) {
                draggedSlider = 0;
                updateValueFromMouse(mouseX, 0);
                return true;
            } else if (isMouseOverSlider(mouseX, mouseY, 1)) {
                draggedSlider = 1;
                updateValueFromMouse(mouseX, 1);
                return true;
            } else if (isMouseOverSlider(mouseX, mouseY, 2)) {
                draggedSlider = 2;
                updateValueFromMouse(mouseX, 2);
                return true;
            }
        }
        
        return false;
    }
    
    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (draggedSlider >= 0) {
            updateValueFromMouse(mouseX, draggedSlider);
            return true;
        }
        return false;
    }
    
    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (draggedSlider >= 0) {
            draggedSlider = -1;
            return true;
        }
        return false;
    }
    
    private boolean isMouseOverSlider(double mouseX, double mouseY, int sliderIndex) {
        int sliderY = getY() + (sliderIndex * (SLIDER_HEIGHT + SPACING));
        return mouseX >= getX() && mouseX <= getX() + width &&
               mouseY >= sliderY && mouseY <= sliderY + SLIDER_HEIGHT;
    }
    
    private void updateValueFromMouse(double mouseX, int sliderIndex) {
        double relativeX = mouseX - getX();
        relativeX = Math.max(0, Math.min(width, relativeX));
        int newValue = (int)((relativeX / width) * 255);
        
        switch (sliderIndex) {
            case 0:
                redValue = newValue;
                break;
            case 1:
                greenValue = newValue;
                break;
            case 2:
                blueValue = newValue;
                break;
        }
        
        if (callback != null) {
            callback.onChanged(getCurrentColor());
        }
    }
    
    /**
     * Get the current RGB color as an integer (0xRRGGBB format)
     */
    public int getCurrentColor() {
        return (redValue << 16) | (greenValue << 8) | blueValue;
    }
    
    /**
     * Set the color from an RGB integer (0xRRGGBB or 0xAARRGGBB format)
     */
    public void setColor(int color) {
        redValue = (color >> 16) & 0xFF;
        greenValue = (color >> 8) & 0xFF;
        blueValue = color & 0xFF;
        
        if (callback != null) {
            callback.onChanged(getCurrentColor());
        }
    }
    
    /**
     * Set individual RGB values (0-255)
     */
    public void setRGB(int r, int g, int b) {
        redValue = Math.max(0, Math.min(255, r));
        greenValue = Math.max(0, Math.min(255, g));
        blueValue = Math.max(0, Math.min(255, b));
        
        if (callback != null) {
            callback.onChanged(getCurrentColor());
        }
    }
    
    private int interpolateColor(int color1, int color2, float fraction) {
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
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        // Accessibility support
        narrationElementOutput.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE, 
            Component.literal("RGB Color Picker"));
    }
}