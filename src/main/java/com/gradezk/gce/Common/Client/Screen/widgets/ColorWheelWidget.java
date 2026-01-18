package com.gradezk.gce.Common.Client.Screen.widgets;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.texture.DynamicTexture;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;

import java.awt.*;
import java.util.function.Consumer;

public class ColorWheelWidget extends AbstractWidget {
    private float hue = 0.0f; // 0-360
    private float saturation = 1.0f; // 0-1
    private float value = 1.0f; // 0-1

    private final Consumer<Integer> onColorChanged;
    private final ResourceLocation handleTexture;

    private boolean draggingWheel = false;
    private boolean draggingValue = false;

    // Layout constants
    private static final int VALUE_BAR_WIDTH = 20;
    private static final int SPACING = 10;
    private int wheelRadius;
    private int wheelCenterX;
    private int wheelCenterY;
    private int valueBarX;

    // Cached textures for performance
    private DynamicTexture wheelTexture;
    private ResourceLocation wheelTextureLocation;
    private DynamicTexture valueBarTexture;
    private ResourceLocation valueBarTextureLocation;
    private float cachedValue = -1;
    private float cachedHue = -1;
    private float cachedSaturation = -1;

    public ColorWheelWidget(int x, int y, int size,
                            ResourceLocation handleTexture,
                            Consumer<Integer> onColorChanged) {
        super(x, y, size + SPACING + VALUE_BAR_WIDTH, size, Component.empty());
        this.handleTexture = handleTexture;
        this.onColorChanged = onColorChanged;

        // Calculate layout
        this.wheelRadius = size / 2;
        this.wheelCenterX = x + wheelRadius;
        this.wheelCenterY = y + wheelRadius;
        this.valueBarX = x + size + SPACING;

        // Pre-generate textures
        generateWheelTexture(size);
        generateWheelMask(size);
        generateValueBarTexture();
    }

    private void generateWheelTexture(int size) {
        NativeImage image = new NativeImage(size, size, true);

        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                int dx = px - wheelRadius;
                int dy = py - wheelRadius;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);

                if (distance <= wheelRadius) {
                    float angle = (float) Math.toDegrees(Math.atan2(dy, dx));
                    if (angle < 0) angle += 360;
                    float sat = distance / wheelRadius;

                    // Generate at full brightness, we'll overlay darkness separately
                    Color color = Color.getHSBColor(angle / 360.0f, sat, 1.0f);
                    int rgba = 0xFF000000 | (color.getBlue() << 16) | (color.getGreen() << 8) | color.getRed();
                    image.setPixelRGBA(px, py, rgba);
                } else {
                    image.setPixelRGBA(px, py, 0);
                }
            }
        }

        wheelTexture = new DynamicTexture(image);
        wheelTextureLocation = Minecraft.getInstance().getTextureManager()
                .register("color_wheel", wheelTexture);
    }

    // Pre-generate brightness overlay mask
    private NativeImage wheelMask;
    private DynamicTexture wheelMaskTexture;
    private ResourceLocation wheelMaskLocation;

    private void generateWheelMask(int size) {
        wheelMask = new NativeImage(size, size, true);

        for (int py = 0; py < size; py++) {
            for (int px = 0; px < size; px++) {
                int dx = px - wheelRadius;
                int dy = py - wheelRadius;
                float distance = (float) Math.sqrt(dx * dx + dy * dy);

                if (distance <= wheelRadius) {
                    // White pixel inside circle
                    wheelMask.setPixelRGBA(px, py, 0xFFFFFFFF);
                } else {
                    // Transparent outside
                    wheelMask.setPixelRGBA(px, py, 0);
                }
            }
        }

        wheelMaskTexture = new DynamicTexture(wheelMask);
        wheelMaskLocation = Minecraft.getInstance().getTextureManager()
                .register("color_wheel_mask", wheelMaskTexture);
    }

    private void generateValueBarTexture() {
        NativeImage image = new NativeImage(VALUE_BAR_WIDTH, height, false);

        Color baseColor = Color.getHSBColor(hue / 360.0f, saturation, 1.0f);

        for (int py = 0; py < height; py++) {
            float v = 1.0f - ((float) py / height);
            int r = (int) (baseColor.getRed() * v);
            int g = (int) (baseColor.getGreen() * v);
            int b = (int) (baseColor.getBlue() * v);

            int rgba = 0xFF000000 | (b << 16) | (g << 8) | r;

            for (int px = 0; px < VALUE_BAR_WIDTH; px++) {
                image.setPixelRGBA(px, py, rgba);
            }
        }

        if (valueBarTexture != null) {
            valueBarTexture.close();
        }

        valueBarTexture = new DynamicTexture(image);
        valueBarTextureLocation = Minecraft.getInstance().getTextureManager()
                .register("value_bar_" + System.nanoTime(), valueBarTexture);

        cachedHue = hue;
        cachedSaturation = saturation;
    }

    @Override
    public void renderWidget(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        // Render color wheel from cached texture
        RenderSystem.setShaderTexture(0, wheelTextureLocation);
        guiGraphics.blit(wheelTextureLocation, getX(), getY(), 0, 0, height, height, height, height);

        // Apply brightness overlay using stencil/mask
        if (value < 1.0f) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();

            int alpha = (int) ((1.0f - value) * 255);
            int darkOverlay = (alpha << 24);

            // Use the pre-generated mask to only darken the circle
            RenderSystem.setShaderTexture(0, wheelMaskLocation);
            RenderSystem.setShaderColor(0, 0, 0, (1.0f - value));
            guiGraphics.blit(wheelMaskLocation, getX(), getY(), 0, 0, height, height, height, height);
            RenderSystem.setShaderColor(1, 1, 1, 1);

            RenderSystem.disableBlend();
        }

        // Draw wheel border
        drawCircleBorder(guiGraphics);

        // Regenerate value bar texture if hue/saturation changed
        if (cachedHue != hue || cachedSaturation != saturation) {
            generateValueBarTexture();
        }

        // Render value bar from cached texture
        RenderSystem.setShaderTexture(0, valueBarTextureLocation);
        guiGraphics.blit(valueBarTextureLocation, valueBarX, getY(), 0, 0,
                VALUE_BAR_WIDTH, height, VALUE_BAR_WIDTH, height);

        // Draw value bar border
        guiGraphics.fill(valueBarX - 1, getY() - 1, valueBarX + VALUE_BAR_WIDTH + 1, getY(), 0xFFFFFFFF);
        guiGraphics.fill(valueBarX - 1, getY() + height, valueBarX + VALUE_BAR_WIDTH + 1, getY() + height + 1, 0xFFFFFFFF);
        guiGraphics.fill(valueBarX - 1, getY() - 1, valueBarX, getY() + height + 1, 0xFFFFFFFF);
        guiGraphics.fill(valueBarX + VALUE_BAR_WIDTH, getY() - 1, valueBarX + VALUE_BAR_WIDTH + 1, getY() + height + 1, 0xFFFFFFFF);

        // Render cursors
        renderWheelCursor(guiGraphics);
        renderValueCursor(guiGraphics);
    }

    private void drawCircleBorder(GuiGraphics guiGraphics) {
        // Simple optimized circle border - only draw 8 octants
        for (int angle = 0; angle < 360; angle += 3) {
            double rad = Math.toRadians(angle);
            int x = wheelCenterX + (int) (Math.cos(rad) * wheelRadius);
            int y = wheelCenterY + (int) (Math.sin(rad) * wheelRadius);
            guiGraphics.fill(x, y, x + 2, y + 2, 0xFFFFFFFF);
        }
    }

    private void renderWheelCursor(GuiGraphics guiGraphics) {
        float angle = (float) Math.toRadians(hue);
        float distance = saturation * wheelRadius;

        int cursorX = wheelCenterX + (int) (Math.cos(angle) * distance);
        int cursorY = wheelCenterY + (int) (Math.sin(angle) * distance);

        int crosshairSize = 5;

        // White outline
        guiGraphics.fill(cursorX - crosshairSize - 1, cursorY - 1, cursorX + crosshairSize + 1, cursorY, 0xFFFFFFFF);
        guiGraphics.fill(cursorX - crosshairSize - 1, cursorY + 1, cursorX + crosshairSize + 1, cursorY + 2, 0xFFFFFFFF);
        guiGraphics.fill(cursorX - 1, cursorY - crosshairSize - 1, cursorX, cursorY + crosshairSize + 1, 0xFFFFFFFF);
        guiGraphics.fill(cursorX + 1, cursorY - crosshairSize - 1, cursorX + 2, cursorY + crosshairSize + 1, 0xFFFFFFFF);

        // Black center
        guiGraphics.fill(cursorX - crosshairSize, cursorY, cursorX + crosshairSize, cursorY + 1, 0xFF000000);
        guiGraphics.fill(cursorX, cursorY - crosshairSize, cursorX + 1, cursorY + crosshairSize, 0xFF000000);
    }

    private void renderValueCursor(GuiGraphics guiGraphics) {
        int cursorY = getY() + (int) ((1.0f - value) * height);

        if (handleTexture != null) {
            RenderSystem.setShaderTexture(0, handleTexture);
            guiGraphics.blit(handleTexture, valueBarX - 2, cursorY - 4, 0, 0, VALUE_BAR_WIDTH + 4, 8, VALUE_BAR_WIDTH + 4, 8);
        } else {
            guiGraphics.fill(valueBarX - 2, cursorY - 1, valueBarX + VALUE_BAR_WIDTH + 2, cursorY, 0xFFFFFFFF);
            guiGraphics.fill(valueBarX - 2, cursorY + 1, valueBarX + VALUE_BAR_WIDTH + 2, cursorY + 2, 0xFFFFFFFF);
            guiGraphics.fill(valueBarX, cursorY, valueBarX + VALUE_BAR_WIDTH, cursorY + 1, 0xFF000000);
        }
    }

    @Override
    public void onClick(double mouseX, double mouseY) {
        if (isInWheel(mouseX, mouseY)) {
            draggingWheel = true;
            updateColorFromMouse(mouseX, mouseY);
        } else if (isInValueBar(mouseX, mouseY)) {
            draggingValue = true;
            updateValueFromMouse(mouseY);
        }
    }

    @Override
    protected void onDrag(double mouseX, double mouseY, double dragX, double dragY) {
        if (draggingWheel) {
            updateColorFromMouse(mouseX, mouseY);
        } else if (draggingValue) {
            updateValueFromMouse(mouseY);
        }
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        draggingWheel = false;
        draggingValue = false;
    }

    private boolean isInWheel(double mouseX, double mouseY) {
        double dx = mouseX - wheelCenterX;
        double dy = mouseY - wheelCenterY;
        double distance = Math.sqrt(dx * dx + dy * dy);
        return distance <= wheelRadius;
    }

    private boolean isInValueBar(double mouseX, double mouseY) {
        return mouseX >= valueBarX && mouseX <= valueBarX + VALUE_BAR_WIDTH &&
                mouseY >= getY() && mouseY <= getY() + height;
    }

    private void updateColorFromMouse(double mouseX, double mouseY) {
        double dx = mouseX - wheelCenterX;
        double dy = mouseY - wheelCenterY;

        double angle = Math.toDegrees(Math.atan2(dy, dx));
        if (angle < 0) angle += 360;
        hue = (float) angle;

        double distance = Math.sqrt(dx * dx + dy * dy);
        saturation = Math.max(0, Math.min(1, (float) (distance / wheelRadius)));

        notifyColorChanged();
    }

    private void updateValueFromMouse(double mouseY) {
        value = Math.max(0, Math.min(1, 1.0f - (float) (mouseY - getY()) / height));
        notifyColorChanged();
    }

    private void notifyColorChanged() {
        Color color = Color.getHSBColor(hue / 360.0f, saturation, value);
        int rgb = color.getRGB() & 0xFFFFFF;
        onColorChanged.accept(0xFF000000 | rgb);
    }

    public void setColor(int rgb) {
        Color color = new Color(rgb);
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        this.hue = hsb[0] * 360.0f;
        this.saturation = hsb[1];
        this.value = hsb[2];
    }

    public int getColor() {
        Color color = Color.getHSBColor(hue / 360.0f, saturation, value);
        return 0xFF000000 | (color.getRGB() & 0xFFFFFF);
    }

    public void cleanup() {
        if (wheelTexture != null) {
            wheelTexture.close();
        }
        if (wheelMaskTexture != null) {
            wheelMaskTexture.close();
        }
        if (valueBarTexture != null) {
            valueBarTexture.close();
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
        narrationElementOutput.add(net.minecraft.client.gui.narration.NarratedElementType.TITLE,
                Component.literal("Color Wheel"));
    }
}