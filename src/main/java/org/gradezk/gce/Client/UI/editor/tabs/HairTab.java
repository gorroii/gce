package org.gradezk.gce.Client.UI.editor.tabs;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ColorSelector;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Client.UI.editor.EditorTextures;
import org.gradezk.gce.Client.UI.editor.EditorWidgets;
import org.gradezk.gce.Utils.ColorUtils;
import org.gradezk.gce.Utils.GceTextures;
import org.gradezk.gce.api.editor.EditorTab;
import org.gradezk.gce.api.editor.EditorTabContext;
import org.gradezk.gce.gcemod;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Hair style, facial hair and hair colour. */
public final class HairTab implements EditorTab {

    private static final int MAX_HAIR_STYLES = 20;
    private static final int MAX_FACIAL_HAIR = 10;
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "hair");

    private final List<Integer> hairOptions = new ArrayList<>();
    private final List<Integer> facialOptions = new ArrayList<>();
    private final List<Button> hairButtons = new ArrayList<>();
    private final List<Button> facialButtons = new ArrayList<>();

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Component title() {
        return Component.literal("HAIR");
    }

    @Override
    public ResourceLocation icon() {
        return EditorTextures.ICON_HAIR;
    }

    @Override
    public int order() {
        return 20;
    }

    @Override
    public UIElement buildOptions(EditorTabContext ctx) {
        hairOptions.clear();
        facialOptions.clear();
        hairButtons.clear();
        facialButtons.clear();
        scanOptions();

        var root = EditorWidgets.optionsRoot();

        var hair = EditorWidgets.section("HAIR STYLE");
        hair.addChild(optionGrid(hairOptions, hairButtons, index -> {
            ctx.apply(ctx.data().withOldHair(ctx.data().getHair()).withHair(index));
            refresh(ctx.data());
        }));
        root.addChild(hair);

        var facial = EditorWidgets.section("FACIAL HAIR");
        facial.addChild(optionGrid(facialOptions, facialButtons, index -> {
            ctx.apply(ctx.data().withFacialHair(index));
            refresh(ctx.data());
        }));
        root.addChild(facial);

        var color = EditorWidgets.section("HAIR COLOUR");
        ColorSelector picker = EditorWidgets.colorPicker(
                ctx.data().getHairColor(),
                value -> ctx.apply(ctx.data().withHairColor(value)));
        color.addChild(picker);
        root.addChild(color);

        refresh(ctx.data());
        return root;
    }

    private void scanOptions() {
        var resources = Minecraft.getInstance().getResourceManager();
        hairOptions.add(0);
        for (int i = 1; i < MAX_HAIR_STYLES; i++) {
            if (resources.getResource(GceTextures.hair(i)).isPresent()) {
                hairOptions.add(i);
            }
        }
        facialOptions.add(0);
        for (int i = 1; i < MAX_FACIAL_HAIR; i++) {
            if (resources.getResource(GceTextures.facialHair(i)).isPresent()) {
                facialOptions.add(i);
            }
        }
    }

    private UIElement optionGrid(List<Integer> options, List<Button> out, IntConsumer select) {
        var grid = EditorWidgets.wrapGrid(4.0F);
        for (int option : options) {
            var button = EditorWidgets.flatButton(option == 0 ? "NONE" : String.valueOf(option));
            button.layout(layout -> {
                layout.width(EditorWidgets.s(option == 0 ? 70.0F : 46.0F));
                layout.height(EditorWidgets.s(44.0F));
            });
            button.textStyle(style -> style.fontSize(EditorWidgets.s(option == 0 ? 6.0F : 8.0F)));
            button.setOnClick(event -> select.accept(option));
            out.add(button);
            grid.addChild(button);
        }
        return grid;
    }

    @Override
    public List<Component> summary(IEditor data) {
        return List.of(
                Component.literal("Style: " + (data.getHair() == 0 ? "None" : data.getHair())),
                Component.literal("Facial: " + (data.getFacialHair() == 0 ? "None" : data.getFacialHair())),
                Component.literal("Colour: " + ColorUtils.hex(data.getHairColor()))
        );
    }

    @Override
    public Component description() {
        return Component.literal("Choose a cut, facial hair and a colour.");
    }

    @Override
    public void refresh(IEditor data) {
        for (int i = 0; i < hairButtons.size() && i < hairOptions.size(); i++) {
            EditorWidgets.setSelected(hairButtons.get(i), data.getHair() == hairOptions.get(i));
        }
        for (int i = 0; i < facialButtons.size() && i < facialOptions.size(); i++) {
            EditorWidgets.setSelected(facialButtons.get(i), data.getFacialHair() == facialOptions.get(i));
        }
    }

}
