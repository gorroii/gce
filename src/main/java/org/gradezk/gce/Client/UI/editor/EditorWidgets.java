package org.gradezk.gce.Client.UI.editor;

import com.lowdragmc.lowdraglib2.gui.texture.ColorRectTexture;
import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.texture.SDFRectTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.TextWrap;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ColorSelector;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.FlexWrap;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

import java.util.function.IntConsumer;

/**
 * Shared widget builders for the floating-HUD editor.
 * <p>
 * The new design draws its chrome procedurally with SDF rectangles and thin
 * colour lines, so the UI no longer depends on panel/button PNGs. Only content
 * art (scene, tab icons, character previews) is still supplied as textures.
 */
public final class EditorWidgets {

    // ------------------------------------------------------------------
    // Palette
    // ------------------------------------------------------------------
    public static final int ACCENT = 0xFFC9A55F;
    public static final int ACCENT_BRIGHT = 0xFFE7CD91;
    public static final int TEXT = 0xFFE9E2D2;
    public static final int TEXT_DIM = 0xFFB3A98F;
    public static final int TEXT_FAINT = 0xFF8D8471;
    public static final int TEXT_LIGHT = 0xFFFFFFFF;
    public static final int DANGER = 0xFFD77A6A;

    public static final int LINE = 0x33C9A55F;
    public static final int PANEL_DARK = 0x66080A07;
    public static final int PANEL_DARKER = 0x99080A07;

    private static float uiScale = 1.0F;

    private EditorWidgets() {
    }

    // ------------------------------------------------------------------
    // Scale
    // ------------------------------------------------------------------

    /** Called once before the UI is built; keeps the HUD the same relative size. */
    public static void setScale(float scale) {
        uiScale = Mth.clamp(scale, 0.7F, 1.45F);
    }

    public static float scale() {
        return uiScale;
    }

    /** Scales a design-space size into GUI pixels. */
    public static float s(float value) {
        return value * uiScale;
    }

    // ------------------------------------------------------------------
    // Textures
    // ------------------------------------------------------------------

    public static IGuiTexture fill(int color, float radius) {
        return SDFRectTexture.of(color).setRadius(s(radius));
    }

    public static IGuiTexture outline(int fill, int border, float radius) {
        return SDFRectTexture.of(fill)
                .setRadius(s(radius))
                .setBorderColor(border)
                .setStroke(Math.max(1.0F, s(1.0F)));
    }

    public static IGuiTexture circle(int fill, int border) {
        return outline(fill, border, 999.0F);
    }

    public static IGuiTexture line(int color) {
        return new ColorRectTexture(color);
    }

    // ------------------------------------------------------------------
    // Primitives
    // ------------------------------------------------------------------

    public static UIElement panel(IGuiTexture background) {
        return new UIElement().style(style -> style.background(background));
    }

    public static UIElement spacer() {
        return new UIElement().layout(layout -> layout.flex(1));
    }

    public static UIElement divider() {
        return new UIElement()
                .style(style -> style.background(line(LINE)))
                .layout(layout -> {
                    layout.widthPercent(100);
                    layout.height(Math.max(1.0F, s(1.0F)));
                });
    }

    public static Label label(String text, int color, float size) {
        var label = new Label();
        label.setText(Component.literal(text));
        label.textStyle(style -> style
                .fontSize(s(size))
                .textColor(color)
                .adaptiveWidth(true)
                .adaptiveHeight(true)
                .textShadow(isLightText(color)));
        label.layout(layout -> layout.height(s(size + 4.0F)));
        return label;
    }

    public static Label centeredLabel(String text, int color, float size) {
        var label = label(text, color, size);
        label.textStyle(style -> style.textAlignHorizontal(Horizontal.CENTER));
        label.layout(layout -> layout.widthPercent(100));
        return label;
    }

    public static Label wrappedLabel(String text, int color, float size) {
        var label = label(text, color, size);
        label.textStyle(style -> style
                .adaptiveWidth(false)
                .adaptiveHeight(true)
                .textWrap(TextWrap.WRAP)
                .lineSpacing(s(1.5F)));
        label.layout(layout -> {
            layout.widthPercent(100);
            layout.heightAuto();
        });
        return label;
    }

    public static Label heading(String text) {
        var label = new Label();
        label.setText(Component.literal(text));
        label.textStyle(style -> style
                .fontSize(s(7.0F))
                .textColor(TEXT_LIGHT)
                .adaptiveWidth(true)
                .adaptiveHeight(true)
                .textShadow(true));
        label.layout(layout -> {
            layout.height(s(11.0F));
            layout.alignSelf(AlignItems.CENTER);
            layout.justifySelf(AlignItems.CENTER);
        });
        return label;
    }

    // ------------------------------------------------------------------
    // Buttons
    // ------------------------------------------------------------------

    private static IGuiTexture buttonTexture(boolean hovered) {
        return outline(hovered ? 0x8C0A0C08 : 0x590A0C08,
                hovered ? 0x66C9A55F : 0x30C9A55F, 3.0F);
    }

    public static Button flatButton(String text) {
        var button = new Button().setText(text, false);
        button.layout(layout -> layout.height(s(22.0F)));
        button.textStyle(style -> style
                .fontSize(s(6.5F))
                .textColor(TEXT)
                .textShadow(true));
        button.buttonStyle(style -> style
                .baseTexture(buttonTexture(false))
                .hoverTexture(buttonTexture(true))
                .pressedTexture(outline(0xB30A0C08, 0x99C9A55F, 3.0F)));
        return button;
    }

    public static Button smallButton(String text, float width) {
        var button = flatButton(text);
        button.layout(layout -> {
            layout.width(s(width));
            layout.height(s(20.0F));
        });
        return button;
    }

    public static Button miniButton(String text) {
        var button = flatButton(text);
        button.layout(layout -> {
            layout.width(s(20.0F));
            layout.height(s(18.0F));
        });
        button.textStyle(style -> style.fontSize(s(6.0F)));
        return button;
    }

    public static Button choiceButton(String text) {
        var button = flatButton(text);
        button.layout(layout -> {
            layout.flex(1);
            layout.height(s(30.0F));
        });
        button.textStyle(style -> style.fontSize(s(7.0F)));
        return button;
    }

    public static Button iconButton(ResourceLocation icon, float width, float height) {
        var button = new Button().noText();
        button.layout(layout -> {
            layout.width(s(width));
            layout.height(s(height));
        });
        IGuiTexture image = EditorTextures.image(icon);
        button.buttonStyle(style -> style
                .baseTexture(image)
                .hoverTexture(image)
                .pressedTexture(image));
        return button;
    }

    /** Selected state for tabs and choice buttons. */
    public static void setSelected(Button button, boolean selected) {
        if (button == null) {
            return;
        }
        button.textStyle(style -> style
                .textColor(selected ? ACCENT_BRIGHT : TEXT)
                .textShadow(true));
        button.buttonStyle(style -> style
                .baseTexture(selected
                        ? outline(0x660A0C08, 0x99C9A55F, 4.0F)
                        : outline(0x400A0C08, 0x26C9A55F, 4.0F))
                .hoverTexture(outline(0x800A0C08, 0x66C9A55F, 4.0F))
                .pressedTexture(outline(0xB30A0C08, 0x99C9A55F, 4.0F)));
    }

    // ------------------------------------------------------------------
    // Sections
    // ------------------------------------------------------------------

    /** Vertical root every tab uses for its option sheet. */
    public static UIElement optionsRoot() {
        return optionsRoot(8.0F);
    }

    public static UIElement optionsRoot(float gap) {
        return new UIElement().layout(layout -> {
            layout.flexDirection(FlexDirection.COLUMN);
            layout.gapAll(s(gap));
            layout.widthPercent(100);
        });
    }

    /** Wrapping row used by every option grid (hair, race, swatches, tattoos). */
    public static UIElement wrapGrid(float gap) {
        return new UIElement().layout(layout -> {
            layout.flexDirection(FlexDirection.ROW);
            layout.wrap(FlexWrap.WRAP);
            layout.gapAll(s(gap));
        });
    }

    /** Transparent option group with a heading rule, matching the reference sheet. */
    public static UIElement section(String title) {
        var box = new UIElement().layout(layout -> {
            layout.flexDirection(FlexDirection.COLUMN);
            layout.gapAll(s(5.0F));
            layout.paddingBottom(s(5.0F));
            layout.minWidth(0);
            layout.widthPercent(100);
        });

        var head = new UIElement().layout(layout -> {
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.gapAll(s(6.0F));
            layout.widthPercent(100);
        });
        head.addChild(heading(title));
        box.addChildren(head, divider());
        return box;
    }

    public static ColorSelector colorPicker(int initialColor, IntConsumer onColor) {
        var picker = new ColorSelector();
        picker.layout(layout -> layout.widthPercent(100));
        picker.setValue(0xFF000000 | (initialColor & 0xFFFFFF), false);
        picker.registerValueListener(color -> onColor.accept(color & 0xFFFFFF));
        return picker;
    }

    // ------------------------------------------------------------------
    // Misc
    // ------------------------------------------------------------------

    public static boolean isLightText(int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        return (r + g + b) / 3 > 150;
    }

    /** A colour sample is data, not chrome: flat fill plus a selection frame. */
    public static IGuiTexture swatch(int color, boolean selected) {
        return outline(0xFF000000 | (color & 0xFFFFFF),
                selected ? ACCENT_BRIGHT : 0x6610130D, 3.0F);
    }

    /** Centred key/value line used by the summary block. */
    public static Label statValue(String key, String value) {
        var label = label(key + "  " + value, TEXT, 7.0F);
        label.textStyle(style -> style
                .textAlignHorizontal(Horizontal.CENTER)
                .textShadow(true));
        label.layout(layout -> layout.widthPercent(100));
        return label;
    }

    /** Small square used as a neutral bullet. */
    public static UIElement bullet() {
        var dot = new UIElement().layout(layout -> {
            layout.width(s(3.0F));
            layout.height(s(3.0F));
        });
        dot.style(style -> style.background(fill(ACCENT_BRIGHT, 0.0F)));
        return dot;
    }

    public static void centerText(Label label) {
        label.textStyle(style -> style
                .textAlignHorizontal(Horizontal.CENTER)
                .textAlignVertical(Vertical.CENTER));
    }
}
