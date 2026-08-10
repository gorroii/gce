package org.gradezk.gce.Client.Screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.gradezk.gce.Utils.ColorUtils;

import java.util.function.IntConsumer;

/**
 * Full HSV color picker: a saturation/value field plus a hue bar.
 * Colors are 24-bit (0xRRGGBB), matching the editor's color fields.
 */
public class ColorPickerWidget extends AbstractWidget {

    public static final int SV_SIZE = 116;
    public static final int HUE_W = 14;
    public static final int GAP = 8;
    public static final int WIDGET_W = SV_SIZE + GAP + HUE_W;
    public static final int WIDGET_H = SV_SIZE + 18;

    private static final int BORDER = 0xFF4A4A4A;
    private static final int TEXT_DIM = 0xFFC8C8C8;

    private final IntConsumer onChange;
    private int color = 0xFFFFFF;
    private boolean draggingSv = false;
    private boolean draggingHue = false;

    public ColorPickerWidget(int x, int y, IntConsumer onChange) {
        super(x, y, WIDGET_W, WIDGET_H, Component.literal("Color Picker"));
        this.onChange = onChange;
    }

    public void setColor(int color) {
        this.color = color & 0xFFFFFF;
    }

    public int getColor() {
        return color;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput narrationElementOutput) {
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        float[] hsv = ColorUtils.rgbToHsv(color);
        float hue = hsv[0];
        int x = getX();
        int y = getY();

        drawSvField(graphics, x, y, hue);
        drawHueBar(graphics, x + SV_SIZE + GAP, y, hue);

        int mx = x + Math.round(hsv[1] * (SV_SIZE - 1));
        int my = y + Math.round((1f - hsv[2]) * (SV_SIZE - 1));
        graphics.fill(mx - 2, my - 2, mx + 3, my + 3, 0xFFFFFFFF);
        graphics.fill(mx - 1, my - 1, mx + 2, my + 2, 0xFF000000);

        graphics.drawString(Minecraft.getInstance().font, String.format("#%06X", color),
                x, y + SV_SIZE + 5, TEXT_DIM, true);
    }

    private void drawSvField(GuiGraphics graphics, int x, int y, float hue) {
        int cols = SV_SIZE / 2;
        for (int i = 0; i < cols; i++) {
            float s = i / (float) (cols - 1);
            graphics.fill(x + i * 2, y, x + i * 2 + 2, y + SV_SIZE,
                    0xFF000000 | ColorUtils.hsvToRgb(hue, s, 1f));
        }
        graphics.fillGradient(x, y, x + SV_SIZE, y + SV_SIZE, 0x00000000, 0xFF000000);
        drawOutline(graphics, x, y, SV_SIZE, SV_SIZE, BORDER);
    }

    private void drawHueBar(GuiGraphics graphics, int x, int y, float hue) {
        int rows = SV_SIZE / 2;
        for (int i = 0; i < rows; i++) {
            float h = i / (float) (rows - 1) * 360f;
            graphics.fill(x, y + i * 2, x + HUE_W, y + i * 2 + 2,
                    0xFF000000 | ColorUtils.hsvToRgb(h, 1f, 1f));
        }
        drawOutline(graphics, x, y, HUE_W, SV_SIZE, BORDER);

        int my = y + Math.round(hue / 360f * (SV_SIZE - 1));
        graphics.fill(x - 2, my - 2, x + HUE_W + 2, my + 3, 0xFFFFFFFF);
        graphics.fill(x - 1, my - 1, x + HUE_W + 1, my + 2, 0xFF000000);
    }

    private static void drawOutline(GuiGraphics graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x - 1, y - 1, x + w + 1, y, color);
        graphics.fill(x - 1, y + h, x + w + 1, y + h + 1, color);
        graphics.fill(x - 1, y, x, y + h, color);
        graphics.fill(x + w, y, x + w + 1, y + h, color);
    }

    // =====================================================================
    // INPUT
    // =====================================================================

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!this.active || !this.visible || button != 0) return false;

        if (insideSv(mouseX, mouseY)) {
            draggingSv = true;
            applySv(mouseX, mouseY);
            return true;
        }
        if (insideHue(mouseX, mouseY)) {
            draggingHue = true;
            applyHue(mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (!this.active || !this.visible || button != 0) return false;

        if (draggingSv) {
            applySv(mouseX, mouseY);
            return true;
        }
        if (draggingHue) {
            applyHue(mouseY);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingSv = false;
        draggingHue = false;
        return false;
    }

    private boolean insideSv(double mouseX, double mouseY) {
        return mouseX >= getX() && mouseX < getX() + SV_SIZE
                && mouseY >= getY() && mouseY < getY() + SV_SIZE;
    }

    private boolean insideHue(double mouseX, double mouseY) {
        return mouseX >= getX() + SV_SIZE + GAP && mouseX < getX() + WIDGET_W
                && mouseY >= getY() && mouseY < getY() + SV_SIZE;
    }

    private void applySv(double mouseX, double mouseY) {
        float s = Mth.clamp((float) ((mouseX - getX()) / SV_SIZE), 0f, 1f);
        float v = 1f - Mth.clamp((float) ((mouseY - getY()) / SV_SIZE), 0f, 1f);
        float[] hsv = ColorUtils.rgbToHsv(color);
        setColorAndNotify(ColorUtils.hsvToRgb(hsv[0], s, v));
    }

    private void applyHue(double mouseY) {
        float hue = Mth.clamp((float) ((mouseY - getY()) / SV_SIZE), 0f, 1f) * 360f;
        float[] hsv = ColorUtils.rgbToHsv(color);
        setColorAndNotify(ColorUtils.hsvToRgb(hue, hsv[1], hsv[2]));
    }

    private void setColorAndNotify(int newColor) {
        if (newColor == color) return;
        color = newColor;
        onChange.accept(color);
    }
}
