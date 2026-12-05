package org.gradezk.gce.Client.UI.editor.tabs;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.AttachmentData.TattooLayer;
import org.gradezk.gce.Client.UI.TattooPreviewElement;
import org.gradezk.gce.Client.UI.editor.EditorTextures;
import org.gradezk.gce.Client.UI.editor.EditorWidgets;
import org.gradezk.gce.Utils.GceTextures;
import org.gradezk.gce.Utils.SkinUtils;
import org.gradezk.gce.api.editor.EditorTab;
import org.gradezk.gce.api.editor.EditorTabContext;
import org.gradezk.gce.gcemod;

import java.util.ArrayList;
import java.util.List;

/** Tattoo catalog plus the ordered layer list. */
public final class TattooTab implements EditorTab {

    private static final int CATALOG_SIZE = 6;
    private static final ResourceLocation ID =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "tattoos");

    private final boolean[] exists = new boolean[CATALOG_SIZE];
    private final ResourceLocation[] previewSkins = new ResourceLocation[CATALOG_SIZE];
    private final TattooPreviewElement[] catalogPreviews = new TattooPreviewElement[CATALOG_SIZE];
    private final List<TattooPreviewElement> layerPreviews = new ArrayList<>();

    private UIElement layerList;
    private Label layerCount;
    private EditorTabContext context;
    private String previewSignature = "";

    @Override
    public ResourceLocation id() {
        return ID;
    }

    @Override
    public Component title() {
        return Component.literal("TATTOOS");
    }

    @Override
    public ResourceLocation icon() {
        return EditorTextures.ICON_TATTOOS;
    }

    @Override
    public int order() {
        return 30;
    }

    @Override
    public UIElement buildOptions(EditorTabContext ctx) {
        this.context = ctx;
        scanCatalog();

        var root = EditorWidgets.optionsRoot();

        var available = EditorWidgets.section("AVAILABLE TATTOOS");
        available.addChild(EditorWidgets.label("Click a design to add a layer.", EditorWidgets.TEXT_DIM, 6));
        var catalog = EditorWidgets.wrapGrid(6.0F);
        for (int id = 0; id < CATALOG_SIZE; id++) {
            catalog.addChild(tattooCell(ctx, id));
        }
        available.addChild(catalog);
        root.addChild(available);

        var layers = EditorWidgets.section("LAYERS");
        layerCount = EditorWidgets.label("Layers (0)", EditorWidgets.TEXT, 6);
        layerList = new UIElement().layout(layout -> {
            layout.flexDirection(FlexDirection.COLUMN);
            layout.gapAll(5);
        });
        layers.addChildren(layerCount, layerList);
        root.addChild(layers);

        rebuildLayers(ctx.data());
        return root;
    }

    private void scanCatalog() {
        var resources = Minecraft.getInstance().getResourceManager();
        for (int i = 0; i < CATALOG_SIZE; i++) {
            exists[i] = resources.getResource(GceTextures.tattoo(i)).isPresent();
        }
    }

    private UIElement tattooCell(EditorTabContext ctx, int id) {
        var cell = EditorWidgets.panel(EditorWidgets.outline(0x330A0C08, 0x2BC9A55F, 5.0F))
                .layout(layout -> {
                    layout.width(EditorWidgets.s(58.0F));
                    layout.height(EditorWidgets.s(84.0F));
                    layout.flexDirection(FlexDirection.COLUMN);
                    layout.alignItems(AlignItems.CENTER);
                    layout.justifyContent(AlignContent.CENTER);
                    layout.gapAll(EditorWidgets.s(2.0F));
                    layout.paddingAll(EditorWidgets.s(3.0F));
                });

        cell.addEventListener(UIEvents.MOUSE_DOWN, event -> {
            addTattoo(ctx, id);
            event.stopPropagation();
        });

        if (exists[id]) {
            var torso = new TattooPreviewElement(ctx.preview(), id);
            torso.setSkin(previewSkins[id]);
            torso.layout(layout -> {
                layout.width(EditorWidgets.s(42.0F));
                layout.height(EditorWidgets.s(52.0F));
            });
            catalogPreviews[id] = torso;
            cell.addChild(torso);
        } else {
            var thumb = EditorWidgets.panel(EditorWidgets.outline(0x400A0C08, 0x1FC9A55F, 4.0F))
                    .layout(layout -> {
                        layout.width(EditorWidgets.s(42.0F));
                        layout.height(EditorWidgets.s(52.0F));
                        layout.alignItems(AlignItems.CENTER);
                        layout.justifyContent(AlignContent.CENTER);
                    });
            thumb.addChild(EditorWidgets.label(String.valueOf(id), EditorWidgets.TEXT_DIM, 10));
            cell.addChild(thumb);
        }

        cell.addChild(EditorWidgets.label("TATTOO " + id, EditorWidgets.TEXT, 5.4F));
        cell.addChild(EditorWidgets.label("+ ADD", EditorWidgets.ACCENT, 5.4F));
        return cell;
    }

    private void addTattoo(EditorTabContext ctx, int id) {
        List<TattooLayer> layers = new ArrayList<>(ctx.data().getTattoos());
        layers.add(new TattooLayer(id));
        ctx.apply(ctx.data().withTattoos(layers));
        rebuildLayers(ctx.data());
    }

    private void moveTattoo(EditorTabContext ctx, int index, int direction) {
        List<TattooLayer> layers = new ArrayList<>(ctx.data().getTattoos());
        int target = index + direction;
        if (index < 0 || target < 0 || index >= layers.size() || target >= layers.size()) {
            return;
        }
        TattooLayer moved = layers.remove(index);
        layers.add(target, moved);
        ctx.apply(ctx.data().withTattoos(layers));
        rebuildLayers(ctx.data());
    }

    private void removeTattoo(EditorTabContext ctx, int index) {
        List<TattooLayer> layers = new ArrayList<>(ctx.data().getTattoos());
        if (index < 0 || index >= layers.size()) {
            return;
        }
        layers.remove(index);
        ctx.apply(ctx.data().withTattoos(layers));
        rebuildLayers(ctx.data());
    }

    private void rebuildLayers(IEditor data) {
        if (layerList == null || context == null) {
            return;
        }
        ensurePreviewSkins(data);

        layerList.clearAllChildren();
        layerPreviews.clear();
        List<TattooLayer> layers = data.getTattoos();
        if (layerCount != null) {
            layerCount.setText(Component.literal("Layers (" + layers.size() + ")"));
        }
        if (layers.isEmpty()) {
            layerList.addChild(EditorWidgets.label("No tattoo layers yet.", EditorWidgets.TEXT_DIM, 6));
            return;
        }
        for (int index = 0; index < layers.size(); index++) {
            layerList.addChild(tattooRow(index, layers.get(index), layers.size()));
        }
    }

    private UIElement tattooRow(int index, TattooLayer layer, int count) {
        var row = EditorWidgets.panel(EditorWidgets.outline(0x330A0C08, 0x24C9A55F, 5.0F))
                .layout(layout -> {
                    layout.flexDirection(FlexDirection.ROW);
                    layout.alignItems(AlignItems.CENTER);
                    layout.gapAll(EditorWidgets.s(5.0F));
                    layout.paddingAll(EditorWidgets.s(3.0F));
                });

        if (layer.id() >= 0 && layer.id() < CATALOG_SIZE && exists[layer.id()]) {
            var torso = new TattooPreviewElement(context.preview(), layer.id());
            torso.setSkin(previewSkins[layer.id()]);
            torso.layout(layout -> {
                layout.width(EditorWidgets.s(26.0F));
                layout.height(EditorWidgets.s(32.0F));
            });
            layerPreviews.add(torso);
            row.addChild(torso);
        } else {
            var thumb = EditorWidgets.panel(EditorWidgets.outline(0x400A0C08, 0x1FC9A55F, 4.0F))
                    .layout(layout -> {
                        layout.width(EditorWidgets.s(26.0F));
                        layout.height(EditorWidgets.s(26.0F));
                        layout.alignItems(AlignItems.CENTER);
                        layout.justifyContent(AlignContent.CENTER);
                    });
            thumb.addChild(EditorWidgets.label(String.valueOf(layer.id()), EditorWidgets.TEXT_DIM, 7));
            row.addChild(thumb);
        }

        var name = EditorWidgets.label("Tattoo " + layer.id(), EditorWidgets.TEXT, 6.5F);
        name.layout(layout -> layout.flex(1));
        row.addChild(name);

        Button up = EditorWidgets.miniButton("^");
        Button down = EditorWidgets.miniButton("v");
        Button remove = EditorWidgets.miniButton("X");
        up.setOnClick(event -> moveTattoo(context, index, -1));
        down.setOnClick(event -> moveTattoo(context, index, 1));
        remove.setOnClick(event -> removeTattoo(context, index));
        up.setActive(index > 0);
        down.setActive(index < count - 1);
        row.addChildren(up, down, remove);
        return row;
    }

    private void ensurePreviewSkins(IEditor data) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        String signature = signature(data);
        if (signature.equals(previewSignature)) {
            return;
        }
        previewSignature = signature;
        SkinUtils.invalidateTattooPreviews();
        for (int id = 0; id < CATALOG_SIZE; id++) {
            previewSkins[id] = exists[id]
                    ? SkinUtils.getTattooPreviewSkin(id, data, mc.player)
                    : null;
            if (catalogPreviews[id] != null) {
                catalogPreviews[id].setSkin(previewSkins[id]);
            }
        }
        for (TattooPreviewElement element : layerPreviews) {
            int id = element.getTattooId();
            element.setSkin(id >= 0 && id < CATALOG_SIZE ? previewSkins[id] : null);
        }
    }

    private static String signature(IEditor data) {
        StringBuilder builder = new StringBuilder()
                .append(data.getGender()).append('|')
                .append(data.getSkinColor()).append('|')
                .append(data.getEyeColor()).append('|')
                .append(data.getHair()).append('|')
                .append(data.getHairColor()).append('|')
                .append(data.getFacialHair()).append('|');
        for (TattooLayer layer : data.getTattoos()) {
            builder.append(layer.id()).append(':').append(layer.color()).append(',');
        }
        return builder.toString();
    }

    @Override
    public List<Component> summary(IEditor data) {
        return List.of(Component.literal("Tattoo layers: " + data.getTattoos().size()));
    }

    @Override
    public Component description() {
        return Component.literal("Stack ink layers, then reorder them to taste.");
    }

    @Override
    public boolean isComplete(IEditor data) {
        return true;
    }

    @Override
    public void refresh(IEditor data) {
        rebuildLayers(data);
    }
}
