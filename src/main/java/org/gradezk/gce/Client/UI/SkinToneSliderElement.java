package org.gradezk.gce.Client.UI;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvent;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.lowdragmc.lowdraglib2.gui.ui.style.BasicStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import org.gradezk.gce.Client.UI.editor.EditorWidgets;
import org.joml.Vector2f;

import java.util.function.IntConsumer;

/**
 * Flat skin-tone selector. The ramp and marker are drawn procedurally from the
 * preset colours, so the widget needs no art assets and scales with the HUD.
 */
public final class SkinToneSliderElement extends UIElement {

    public static final int[] TONES = {
            0xF8D8B8, 0xF0C8A0, 0xE7B98B, 0xD9A97E, 0xCB9B70,
            0xBC8B5F, 0xA9774A, 0x8F5F38, 0x774A29, 0x59351C
    };

    private float position = 0.5F;
    private boolean dragging;
    private IntConsumer onChange = color -> {
    };

    public SkinToneSliderElement() {
        addEventListener(UIEvents.MOUSE_DOWN, this::onMouse);
        addEventListener(UIEvents.DRAG_SOURCE_UPDATE, this::onMouse);
        addEventListener(UIEvents.MOUSE_UP, event -> dragging = false);
    }

    public void setOnChange(IntConsumer onChange) {
        this.onChange = onChange;
    }

    public void setColor(int color) {
        this.position = colorToPosition(color & 0xFFFFFF);
    }

    public int getColor() {
        return positionToColor(position);
    }

    private void onMouse(UIEvent event) {
        if (event.button != 0 || !isActiveInHierarchy()) {
            return;
        }
        float inset = EditorWidgets.s(1.5F);
        Vector2f local = getLocalMouse(event.x, event.y);
        float width = Math.max(1.0F, getSizeWidth() - inset * 2.0F);
        float normalized = (local.x - getPositionX() - inset) / width;
        normalized = Mth.clamp(normalized, 0.0F, 1.0F);

        if (Math.abs(normalized - position) > 0.0001F) {
            position = normalized;
            onChange.accept(getColor());
        }

        if (event.type.equals(UIEvents.MOUSE_DOWN)) {
            dragging = true;
            event.target.startDrag(null, null);
        }
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        GuiGraphics graphics = context.graphics;
        if (graphics == null) {
            return;
        }

        float inset = EditorWidgets.s(1.5F);
        float x = getPositionX() + inset;
        float y = getPositionY() + inset;
        float w = getSizeWidth() - inset * 2.0F;
        float h = getSizeHeight() - inset * 2.0F;
        if (w <= 1 || h <= 1) {
            return;
        }

        int x0 = Math.round(x);
        int y0 = Math.round(y);
        int x1 = Math.round(x + w);
        int y1 = Math.round(y + h);

        // dark frame
        graphics.fill(x0 - 1, y0 - 1, x1 + 1, y1 + 1, 0x6610130D);

        // continuous ramp
        int steps = Math.max(2, Math.min(256, Math.round(w)));
        for (int i = 0; i < steps; i++) {
            int cx0 = x0 + Math.round(w * i / steps);
            int cx1 = x0 + Math.round(w * (i + 1) / steps);
            if (cx1 <= cx0) {
                cx1 = cx0 + 1;
            }
            int color = 0xFF000000 | positionToColor(i / (float) (steps - 1));
            graphics.fill(cx0, y0, cx1, y1, color);
        }

        // marker
        int mx = Math.round(x + w * position);
        int mw = Math.max(2, Math.round(EditorWidgets.s(2.0F)));
        int top = y0 - Math.round(EditorWidgets.s(2.0F));
        int bottom = y1 + Math.round(EditorWidgets.s(2.0F));
        graphics.fill(mx - mw - 1, top, mx + mw + 1, bottom, 0xCC000000);
        graphics.fill(mx - mw, top + 1, mx + mw, bottom - 1, 0xFFFFFFFF);
    }

    private static int positionToColor(float pos) {
        pos = Mth.clamp(pos, 0.0F, 1.0F);
        int segments = TONES.length - 1;
        float scaled = pos * segments;
        int index = (int) scaled;
        if (index >= segments) {
            return TONES[TONES.length - 1];
        }
        float t = scaled - index;
        int c1 = TONES[index];
        int c2 = TONES[index + 1];
        int r = Mth.lerpInt(t, (c1 >> 16) & 0xFF, (c2 >> 16) & 0xFF);
        int g = Mth.lerpInt(t, (c1 >> 8) & 0xFF, (c2 >> 8) & 0xFF);
        int b = Mth.lerpInt(t, c1 & 0xFF, c2 & 0xFF);
        return (r << 16) | (g << 8) | b;
    }

    private static float colorToPosition(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        float bestDistance = Float.MAX_VALUE;
        float bestPosition = 0.5F;
        for (int i = 0; i <= 256; i++) {
            float pos = i / 256.0F;
            int candidate = positionToColor(pos);
            int dr = r - ((candidate >> 16) & 0xFF);
            int dg = g - ((candidate >> 8) & 0xFF);
            int db = b - (candidate & 0xFF);
            float distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                bestPosition = pos;
            }
        }
        return bestPosition;
    }
}
