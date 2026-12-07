package org.gradezk.gce.Client.UI.editor.tabs;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ColorSelector;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Slider;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Client.UI.SkinToneSliderElement;
import org.gradezk.gce.Client.UI.editor.EditorTextures;
import org.gradezk.gce.Client.UI.editor.EditorWidgets;
import org.gradezk.gce.Utils.ColorUtils;
import org.gradezk.gce.api.editor.BodyTabSection;
import org.gradezk.gce.api.editor.BodyTabSections;
import org.gradezk.gce.api.editor.EditorTab;
import org.gradezk.gce.api.editor.EditorTabContext;
import org.gradezk.gce.api.editor.SkinTonePalettes;
import org.gradezk.gce.figura.client.BoobSizing;
import org.gradezk.gce.gcemod;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Gender, skin tone and eye colour. */
public final class BodyTab implements EditorTab {

    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "body");

    private Button maleButton;
    private Button femaleButton;
    private UIElement chestSection;
    private Slider.Horizontal chestSlider;
    private Label chestValue;
    private SkinToneSliderElement toneSlider;
    private Label hexLabel;
    private final List<UIElement> swatches = new ArrayList<>();
    private final List<Integer> swatchColors = new ArrayList<>();
    private final List<BodyTabSection> sections = new ArrayList<>();
    private int[] activePalette = SkinTonePalettes.DEFAULT;

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Component title() {
        return Component.literal("BODY");
    }

    @Override
    public ResourceLocation icon() {
        return EditorTextures.ICON_BODY;
    }

    @Override
    public int order() {
        return 10;
    }

    @Override
    public UIElement buildOptions(EditorTabContext ctx) {
        sections.clear();
        var root = EditorWidgets.optionsRoot(10.0F);

        var gender = EditorWidgets.section("GENDER / PRESENTATION");
        var row = new UIElement().layout(layout -> {
            layout.flexDirection(FlexDirection.ROW);
            layout.gapAll(EditorWidgets.s(6.0F));
        });
        maleButton = genderCard("MALE", EditorTextures.ICON_MALE);
        femaleButton = genderCard("FEMALE", EditorTextures.ICON_FEMALE);
        maleButton.setOnClick(event -> {
            ctx.apply(ctx.data().withGender("male"));
            refresh(ctx.data());
        });
        femaleButton.setOnClick(event -> {
            ctx.apply(ctx.data().withGender("female"));
            refresh(ctx.data());
        });
        row.addChildren(maleButton, femaleButton);
        gender.addChildren(row, EditorWidgets.label(
                "Body model used by clothing layers and the preview.", EditorWidgets.TEXT_DIM, 6));
        root.addChild(gender);

        // Female-only chest size. The value lives in the Figura body config so
        // it applies immediately and matches what /gcefigura boobs reports.
        chestSection = EditorWidgets.section("CHEST");
        chestSlider = new Slider.Horizontal();
        chestSlider.layout(layout -> {
            layout.widthPercent(100);
            layout.height(EditorWidgets.s(18.0F));
        });
        chestSlider.sliderStyle(style -> style
                .trackSize(EditorWidgets.s(3.0F))
                .handleSize(EditorWidgets.s(10.0F))
                .sliderStep(0.05F));
        chestSlider.setRange(0.0F, 1.0F);
        chestSlider.setOnValueChanged(value -> {
            var player = Minecraft.getInstance().player;
            if (player != null) {
                BoobSizing.setSize(player.getUUID(), value);
            }
            updateChestValue(value);
        });
        chestValue = EditorWidgets.label("", EditorWidgets.TEXT_DIM, 6.0F);
        chestSection.addChildren(chestSlider, chestValue);
        root.addChild(chestSection);

        var skin = EditorWidgets.section("SKIN TONE");
        toneSlider = new SkinToneSliderElement();
        toneSlider.layout(layout -> {
            layout.widthPercent(100);
            layout.height(EditorWidgets.s(18.0F));
        });
        activePalette = SkinTonePalettes.resolve(ctx.data());
        toneSlider.setPalette(activePalette);
        toneSlider.setColor(ctx.data().getSkinColor());
        toneSlider.setOnChange(color -> {
            ctx.apply(ctx.data().withSkinColor(color));
            refreshSwatches(ctx.data());
        });
        skin.addChild(toneSlider);

        hexLabel = EditorWidgets.label(ColorUtils.hex(ctx.data().getSkinColor()), EditorWidgets.TEXT, 6);
        skin.addChild(hexLabel);

        var grid = EditorWidgets.wrapGrid(4.0F);
        for (int i = 0; i < SkinToneSliderElement.TONES.length; i++) {
            int index = i;
            int tone = SkinTonePalettes.sample(activePalette, i / (float) (SkinToneSliderElement.TONES.length - 1));
            var swatch = new UIElement().layout(layout -> {
                layout.width(EditorWidgets.s(24.0F));
                layout.height(EditorWidgets.s(18.0F));
            });
            swatch.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                // Read through swatchColors so the click still matches the
                // palette after a race switch rebuilt the ramp.
                int color = swatchColors.get(index);
                ctx.apply(ctx.data().withSkinColor(color));
                toneSlider.setColor(color);
                refreshSwatches(ctx.data());
                event.stopPropagation();
            });
            swatches.add(swatch);
            swatchColors.add(tone);
            grid.addChild(swatch);
        }
        skin.addChild(grid);
        root.addChild(skin);

        var eyes = EditorWidgets.section("EYE COLOUR");
        ColorSelector picker = EditorWidgets.colorPicker(
                ctx.data().getEyeColor(),
                color -> ctx.apply(ctx.data().withEyeColor(color)));
        eyes.addChild(picker);
        root.addChild(eyes);

        // Race/species body presentation contributed through the API.
        for (BodyTabSection section : BodyTabSections.sections()) {
            sections.add(section);
            root.addChild(section.build(ctx));
        }

        refresh(ctx.data());
        return root;
    }

    @Override
    public List<Component> summary(IEditor data) {
        return List.of(
                Component.literal("Gender: " + (data.isMale() ? "Male" : "Female")),
                Component.literal("Skin: " + ColorUtils.hex(data.getSkinColor())),
                Component.literal("Eyes: " + ColorUtils.hex(data.getEyeColor()))
        );
    }

    @Override
    public Component description() {
        return Component.literal("Shape the body your gear will sit on.");
    }

    @Override
    public void refresh(IEditor data) {
        applyPalette(data);
        EditorWidgets.setSelected(maleButton, data.isMale());
        EditorWidgets.setSelected(femaleButton, data.isFemale());
        if (toneSlider != null) {
            toneSlider.setColor(data.getSkinColor());
        }
        if (hexLabel != null) {
            hexLabel.setText(Component.literal(ColorUtils.hex(data.getSkinColor())));
        }
        refreshSwatches(data);
        refreshChest(data);
        for (BodyTabSection section : sections) {
            section.refresh(data);
        }
    }

    /** The slider only applies while the female body layer is in use. */
    private void refreshChest(IEditor data) {
        if (chestSection != null) {
            chestSection.setDisplay(data.isFemale());
        }
        if (chestSlider != null) {
            var player = Minecraft.getInstance().player;
            float size = player != null ? BoobSizing.size(player.getUUID()) : 0.0F;
            chestSlider.setValue(size, false);
            updateChestValue(size);
        }
    }

    private void updateChestValue(float value) {
        if (chestValue != null) {
            chestValue.setText(Component.literal(
                    String.format(Locale.ROOT, "Size: %d%%", Math.round(value * 100.0F))));
        }
    }

    /**
     * Applies the ramp the current sheet resolves to. Called on every refresh
     * so switching race updates the slider and swatches immediately.
     */
    private void applyPalette(IEditor data) {
        int[] palette = SkinTonePalettes.resolve(data);
        if (Arrays.equals(palette, activePalette)) {
            return;
        }
        activePalette = palette;
        if (toneSlider != null) {
            toneSlider.setPalette(palette);
            toneSlider.setColor(data.getSkinColor());
        }
        int count = swatchColors.size();
        for (int i = 0; i < count; i++) {
            float position = count == 1 ? 0.0F : i / (float) (count - 1);
            swatchColors.set(i, SkinTonePalettes.sample(palette, position));
        }
    }

    private void refreshSwatches(IEditor data) {
        int current = data.getSkinColor() & 0xFFFFFF;
        for (int i = 0; i < swatches.size(); i++) {
            int color = swatchColors.get(i);
            boolean selected = (color & 0xFFFFFF) == current;
            swatches.get(i).style(style -> style.background(EditorWidgets.swatch(color, selected)));
        }
    }

    /** Large icon card in the floating-HUD style: emblem above a caption. */
    private static Button genderCard(String caption, ResourceLocation icon) {
        var button = new Button().noText();
        button.layout(layout -> {
            layout.flex(1);
            layout.height(EditorWidgets.s(62.0F));
            layout.flexDirection(FlexDirection.COLUMN);
            layout.alignItems(AlignItems.CENTER);
            layout.justifyContent(dev.vfyjxf.taffy.style.AlignContent.CENTER);
            layout.gapAll(EditorWidgets.s(4.0F));
            layout.paddingAll(EditorWidgets.s(4.0F));
        });
        button.buttonStyle(style -> style
                .baseTexture(EditorWidgets.outline(0x400A0C08, 0x26C9A55F, 4))
                .hoverTexture(EditorWidgets.outline(0x800A0C08, 0x66C9A55F, 4))
                .pressedTexture(EditorWidgets.outline(0xB30A0C08, 0x99C9A55F, 4)));
        var iconElement = EditorWidgets.panel(EditorTextures.image(icon))
                .layout(layout -> {
                    layout.width(EditorWidgets.s(26.0F));
                    layout.height(EditorWidgets.s(26.0F));
                });
        button.addChildren(iconElement, EditorWidgets.label(caption, EditorWidgets.TEXT, 6.4F));
        return button;
    }
}
