package org.gradezk.gce.Client.UI;

import com.lowdragmc.lowdraglib2.gui.texture.IGuiTexture;
import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.data.Horizontal;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollDisplay;
import com.lowdragmc.lowdraglib2.gui.ui.data.ScrollerMode;
import com.lowdragmc.lowdraglib2.gui.ui.data.Vertical;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Button;
import com.lowdragmc.lowdraglib2.gui.ui.elements.Label;
import com.lowdragmc.lowdraglib2.gui.ui.elements.ScrollerView;
import com.lowdragmc.lowdraglib2.gui.ui.event.UIEvents;
import dev.vfyjxf.taffy.style.AlignContent;
import dev.vfyjxf.taffy.style.AlignItems;
import dev.vfyjxf.taffy.style.FlexDirection;
import dev.vfyjxf.taffy.style.TaffyPosition;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Client.UI.editor.EditorTextures;
import org.gradezk.gce.Client.UI.editor.EditorWidgets;
import org.gradezk.gce.Client.UI.editor.tabs.BodyTab;
import org.gradezk.gce.Client.UI.editor.tabs.HairTab;
import org.gradezk.gce.Client.UI.editor.tabs.TattooTab;
import org.gradezk.gce.Utils.SkinUtils;
import org.gradezk.gce.api.editor.EditorTab;
import org.gradezk.gce.api.editor.EditorTabContext;
import org.gradezk.gce.api.editor.EditorTabRegistry;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Floating-HUD character editor.
 * <p>
 * The screen is built from four overlay regions on top of the scenic stage:
 * a top step rail, a left step/medallion block, a right option sheet and a
 * bottom action bar. The character itself is rendered by
 * {@link PlayerPreviewElement} between the left and right blocks. Steps come
 * from {@link EditorTabRegistry}, so other mods can still add or reorder them.
 */
public final class EditorUI {

    public interface Host {
        IEditor data();

        void update(IEditor data);

        void done();

        void cancel();

        default boolean isCreation() {
            return false;
        }
    }

    private final Host host;
    private final List<EditorTab> tabs = new ArrayList<>();
    private final Map<EditorTab, UIElement> optionPanels = new LinkedHashMap<>();
    private final Map<EditorTab, UIElement> navItems = new LinkedHashMap<>();
    private final Map<EditorTab, Label> navLabels = new LinkedHashMap<>();
    private final Map<EditorTab, UIElement> navUnderlines = new LinkedHashMap<>();

    private EditorTab activeTab;
    private PlayerPreviewElement preview;
    private UIElement optionsHost;
    private UIElement emblemIcon;
    private UIElement prevEmblemIcon;
    private UIElement nextEmblemIcon;
    private Label activeTitle;
    private Label activeDescription;
    private Label sheetName;
    private Label sheetStep;
    private UIElement summaryList;
    private Button fullBodyButton;
    private Button headButton;
    private boolean headView;

    public EditorUI(Host host) {
        this.host = host;
    }

    public UIElement buildRoot() {
        EditorWidgets.setScale(Minecraft.getInstance().getWindow().getGuiScaledHeight() / 540.0F);

        tabs.clear();
        tabs.addAll(EditorTabRegistry.tabs());
        if (tabs.isEmpty()) {
            // Safety net for a client setup ordering problem.
            tabs.add(new BodyTab());
            tabs.add(new HairTab());
            tabs.add(new TattooTab());
        }

        var root = new UIElement()
                .style(style -> style.background(EditorTextures.image(EditorTextures.STAGE)))
                .layout(layout -> {
                    layout.widthPercent(100);
                    layout.heightPercent(100);
                });

        // Order matters: the character sits behind every interactive overlay.
        root.addChild(buildStage());
        root.addChild(buildLeftPanel());
        root.addChild(buildRightPanel());
        root.addChild(buildTopBar());
        root.addChild(buildBottomBar());

        EditorTab first = firstVisibleTab();
        if (first != null) {
            showTab(first);
        }
        refreshAll();
        return root;
    }

    private IEditor data() {
        return host.data();
    }

    private void change(IEditor next) {
        host.update(next);
    }

    public void onDataChanged() {
        SkinUtils.invalidateEditorPreviewSkin();
        for (EditorTab tab : tabs) {
            tab.refresh(data());
        }
        refreshAll();
    }

    // =================================================================
    // TEXT HELPERS
    // =================================================================

    private static Label text(String value, int color, float size, Horizontal align) {
        var label = new Label();
        label.setText(Component.literal(value));
        label.textStyle(style -> style
                .fontSize(EditorWidgets.s(size))
                .textColor(color)
                .adaptiveWidth(false)
                .adaptiveHeight(false)
                .textAlignHorizontal(align)
                .textAlignVertical(Vertical.CENTER)
                .textShadow(EditorWidgets.isLightText(color)));
        label.layout(layout -> {
            layout.widthPercent(100);
            layout.height(EditorWidgets.s(size + 3.0F));
        });
        return label;
    }

    private static Label componentText(Component value, int color, float size, Horizontal align) {
        var label = text(value.getString(), color, size, align);
        label.setText(value);
        return label;
    }

    private static Label navLabel(EditorTab tab) {
        var label = new Label();
        label.setText(tab.title());
        label.textStyle(style -> style
                .fontSize(EditorWidgets.s(8.0F))
                .textColor(EditorWidgets.TEXT_DIM)
                .adaptiveWidth(true)
                .adaptiveHeight(true)
                .textShadow(true));
        label.layout(layout -> layout.height(EditorWidgets.s(12.0F)));
        return label;
    }

    // =================================================================
    // STAGE
    // =================================================================

    private UIElement buildStage() {
        preview = new PlayerPreviewElement();
        preview.layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.leftPercent(31);
            layout.rightPercent(28);
            layout.topPercent(8);
            layout.bottomPercent(7);
        });
        return preview;
    }

    // =================================================================
    // TOP RAIL: steps, close
    // =================================================================

    private UIElement buildTopBar() {
        var bar = new UIElement().layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.left(0);
            layout.right(0);
            layout.top(0);
            layout.height(EditorWidgets.s(48));
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.paddingHorizontal(EditorWidgets.s(18));
            layout.gapAll(EditorWidgets.s(16));
        });

        var steps = new UIElement().layout(layout -> {
            layout.flex(1);
            layout.heightPercent(100);
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.gapAll(EditorWidgets.s(14));
        });

        for (EditorTab tab : tabs) {
            var item = new UIElement().layout(layout -> {
                layout.heightPercent(100);
                layout.flexDirection(FlexDirection.COLUMN);
                layout.alignItems(AlignItems.CENTER);
                layout.justifyContent(AlignContent.CENTER);
                layout.gapAll(EditorWidgets.s(2));
            });

            var label = navLabel(tab);
            var underline = new UIElement()
                    .style(style -> style.background(EditorWidgets.line(EditorWidgets.ACCENT)))
                    .layout(layout -> {
                        layout.widthPercent(100);
                        layout.height(Math.max(1.0F, EditorWidgets.s(1.0F)));
                    });
            underline.setDisplay(false);

            navLabels.put(tab, label);
            navUnderlines.put(tab, underline);
            navItems.put(tab, item);

            item.addChildren(label, underline);
            item.addEventListener(UIEvents.MOUSE_ENTER, event -> {
                if (tab != activeTab) {
                    label.textStyle(style -> style.textColor(EditorWidgets.TEXT));
                }
            });
            item.addEventListener(UIEvents.MOUSE_LEAVE, event -> {
                if (tab != activeTab) {
                    label.textStyle(style -> style.textColor(EditorWidgets.TEXT_DIM));
                }
            });
            item.addEventListener(UIEvents.MOUSE_DOWN, event -> {
                showTab(tab);
                event.stopPropagation();
            });
            steps.addChild(item);
        }

        bar.addChild(steps);

        if (!host.isCreation()) {
            var close = new Button().setText("X", false);
            close.layout(layout -> {
                layout.width(EditorWidgets.s(22));
                layout.height(EditorWidgets.s(22));
            });
            close.textStyle(style -> style
                    .fontSize(EditorWidgets.s(7.0F))
                    .textColor(EditorWidgets.TEXT_DIM)
                    .textShadow(true));
            close.buttonStyle(style -> style
                    .baseTexture(EditorWidgets.outline(0x590A0C08, 0x44C9A55F, 3))
                    .hoverTexture(EditorWidgets.outline(0x8C0A0C08, 0x88C9A55F, 3))
                    .pressedTexture(EditorWidgets.outline(0xB30A0C08, 0x99C9A55F, 3)));
            close.setOnClick(event -> host.cancel());
            bar.addChild(close);
        }

        return bar;
    }

    // =================================================================
    // LEFT BLOCK: step emblem, title, description, current selection
    // =================================================================

    private UIElement buildLeftPanel() {
        var panel = new UIElement().layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.leftPercent(4);
            layout.topPercent(15);
            layout.widthPercent(30);
            layout.flexDirection(FlexDirection.COLUMN);
            layout.alignItems(AlignItems.CENTER);
            layout.gapAll(EditorWidgets.s(4));
        });

        // ---- emblem row ----
        var emblemRow = new UIElement().layout(layout -> {
            layout.widthPercent(100);
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.justifyContent(AlignContent.CENTER);
            layout.gapAll(EditorWidgets.s(7));
        });

        var prevEmblem = miniEmblem(true);
        var prevArrow = arrow("<", () -> cycleTab(-1));
        var nextArrow = arrow(">", () -> cycleTab(1));
        var nextEmblem = miniEmblem(false);

        var medallion = new UIElement()
                .style(style -> style.background(EditorWidgets.circle(0x990A0C08, 0x99C9A55F)))
                .layout(layout -> {
                    layout.width(EditorWidgets.s(54));
                    layout.height(EditorWidgets.s(54));
                    layout.alignItems(AlignItems.CENTER);
                    layout.justifyContent(AlignContent.CENTER);
                });
        emblemIcon = new UIElement().layout(layout -> {
            layout.width(EditorWidgets.s(30));
            layout.height(EditorWidgets.s(30));
        });
        medallion.addChild(emblemIcon);

        emblemRow.addChildren(prevEmblem, prevArrow, medallion, nextArrow, nextEmblem);

        // ---- title + flourish ----
        activeTitle = text("", EditorWidgets.TEXT_LIGHT, 23.0F, Horizontal.CENTER);
        activeTitle.layout(layout -> layout.height(EditorWidgets.s(27.0F)));

        var flourish = new UIElement().layout(layout -> {
            layout.widthPercent(58);
            layout.height(EditorWidgets.s(7));
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.gapAll(EditorWidgets.s(4));
        });
        flourish.addChildren(
                goldLine(),
                EditorWidgets.bullet(),
                goldLine()
        );

        // ---- description ----
        activeDescription = EditorWidgets.wrappedLabel("", 0xFFD8D0BE, 7.6F);
        activeDescription.textStyle(style -> style.textAlignHorizontal(Horizontal.CENTER));
        activeDescription.layout(layout -> {
            layout.widthPercent(84);
            layout.heightAuto();
        });

        // ---- section label ----
        var sectionHead = new UIElement().layout(layout -> {
            layout.widthPercent(78);
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.gapAll(EditorWidgets.s(5));
            layout.marginTop(EditorWidgets.s(6));
        });
        var sectionText = text("CURRENT SELECTION", EditorWidgets.ACCENT, 5.6F, Horizontal.CENTER);
        sectionText.layout(layout -> layout.height(EditorWidgets.s(8.0F)));
        sectionHead.addChildren(goldLine(), sectionText, goldLine());

        summaryList = new UIElement().layout(layout -> {
            layout.widthPercent(88);
            layout.flexDirection(FlexDirection.COLUMN);
            layout.alignItems(AlignItems.CENTER);
            layout.gapAll(EditorWidgets.s(2));
        });

        panel.addChildren(emblemRow, activeTitle, flourish, activeDescription, sectionHead, summaryList);
        return panel;
    }

    private UIElement miniEmblem(boolean previous) {
        var container = new UIElement()
                .style(style -> {
                    style.background(EditorWidgets.circle(0x330A0C08, 0x44C9A55F));
                    style.opacity(0.55F);
                })
                .layout(layout -> {
                    layout.width(EditorWidgets.s(25));
                    layout.height(EditorWidgets.s(25));
                    layout.alignItems(AlignItems.CENTER);
                    layout.justifyContent(AlignContent.CENTER);
                });
        var icon = new UIElement().layout(layout -> {
            layout.width(EditorWidgets.s(15));
            layout.height(EditorWidgets.s(15));
        });
        if (previous) {
            prevEmblemIcon = icon;
        } else {
            nextEmblemIcon = icon;
        }
        container.addChild(icon);
        return container;
    }

    private UIElement arrow(String glyph, Runnable action) {
        var button = new Button().setText(glyph, false);
        button.layout(layout -> {
            layout.width(EditorWidgets.s(22));
            layout.height(EditorWidgets.s(28));
        });
        button.textStyle(style -> style
                .fontSize(EditorWidgets.s(13.0F))
                .textColor(EditorWidgets.TEXT_DIM)
                .textShadow(true));
        button.buttonStyle(style -> style
                .baseTexture(EditorWidgets.fill(0x00000000, 0))
                .hoverTexture(EditorWidgets.fill(0x260A0C08, 3))
                .pressedTexture(EditorWidgets.fill(0x440A0C08, 3)));
        button.setOnClick(event -> action.run());
        return button;
    }

    private UIElement goldLine() {
        var line = new UIElement()
                .style(style -> style.background(EditorWidgets.line(0x55C9A55F)))
                .layout(layout -> {
                    layout.flex(1);
                    layout.height(Math.max(1.0F, EditorWidgets.s(1.0F)));
                });
        return line;
    }

    // =================================================================
    // RIGHT SHEET: character name + active step options
    // =================================================================

    private UIElement buildRightPanel() {
        var panel = new UIElement().layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.rightPercent(3);
            layout.topPercent(14);
            layout.widthPercent(27);
            layout.bottomPercent(11);
            layout.flexDirection(FlexDirection.COLUMN);
            layout.gapAll(EditorWidgets.s(3));
            layout.minHeight(0);
        });

        var head = new UIElement().layout(layout -> {
            layout.widthPercent(100);
            layout.flexDirection(FlexDirection.COLUMN);
            layout.alignItems(AlignItems.END);
            layout.gapAll(EditorWidgets.s(1));
        });
        sheetName = text(playerName(), EditorWidgets.TEXT_LIGHT, 11.0F, Horizontal.RIGHT);
        sheetStep = text("", EditorWidgets.TEXT_DIM, 6.6F, Horizontal.RIGHT);
        head.addChildren(sheetName, sheetStep);
        panel.addChildren(head, EditorWidgets.divider());

        var scroller = new ScrollerView();
        scroller.layout(layout -> {
            layout.flex(1);
            layout.minHeight(0);
            layout.widthPercent(100);
        });
        scroller.viewPort(port -> port
                .style(style -> style.backgroundTexture(IGuiTexture.EMPTY))
                .layout(layout -> {
                    layout.paddingAll(0);
                    layout.flex(1);
                }));
        scroller.viewContainer(container -> container.layout(layout -> {
            layout.flexDirection(FlexDirection.COLUMN);
            layout.gapAll(EditorWidgets.s(9));
            layout.paddingTop(EditorWidgets.s(4));
            layout.widthPercent(100);
        }));
        scroller.scrollerStyle(style -> style
                .mode(ScrollerMode.VERTICAL)
                .verticalScrollDisplay(ScrollDisplay.AUTO));

        optionsHost = scroller.viewContainer;

        EditorTabContext context = new EditorTabContext(this::data, this::change, preview);
        for (EditorTab tab : tabs) {
            UIElement options = tab.buildOptions(context);
            options.setDisplay(false);
            optionPanels.put(tab, options);
            optionsHost.addChild(options);
        }
        panel.addChild(scroller);
        return panel;
    }

    private static String playerName() {
        var player = Minecraft.getInstance().player;
        return player != null ? player.getGameProfile().getName() : "Adventurer";
    }

    // =================================================================
    // BOTTOM BAR: preview controls, confirm, hints
    // =================================================================

    private UIElement buildBottomBar() {
        var bar = new UIElement().layout(layout -> {
            layout.positionType(TaffyPosition.ABSOLUTE);
            layout.left(0);
            layout.right(0);
            layout.bottom(0);
            layout.height(EditorWidgets.s(42));
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.paddingHorizontal(EditorWidgets.s(18));
            layout.gapAll(EditorWidgets.s(12));
        });

        // ---- preview controls (reference party-slot row) ----
        var controls = new UIElement().layout(layout -> {
            layout.flex(1);
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.gapAll(EditorWidgets.s(4));
        });

        fullBodyButton = EditorWidgets.smallButton("FULL", 40);
        headButton = EditorWidgets.smallButton("HEAD", 36);
        var rotateLeft = EditorWidgets.miniButton("<");
        var rotateRight = EditorWidgets.miniButton(">");
        var reset = EditorWidgets.miniButton("R");
        fullBodyButton.setOnClick(event -> setHeadView(false));
        headButton.setOnClick(event -> setHeadView(true));
        rotateLeft.setOnClick(event -> preview.rotate(-15.0F));
        rotateRight.setOnClick(event -> preview.rotate(15.0F));
        reset.setOnClick(event -> preview.setPreviewRot(0.0F));
        controls.addChildren(fullBodyButton, headButton, rotateLeft, rotateRight, reset);

        // ---- confirm pill ----
        var confirm = new Button().noText();
        confirm.layout(layout -> {
            layout.width(EditorWidgets.s(214));
            layout.height(EditorWidgets.s(28));
        });
        confirm.buttonStyle(style -> style
                .baseTexture(EditorWidgets.outline(0xB30A0C08, 0x99C9A55F, 14))
                .hoverTexture(EditorWidgets.outline(0xCC0A0C08, 0xCCC9A55F, 14))
                .pressedTexture(EditorWidgets.outline(0xE60A0C08, 0xE6C9A55F, 14)));
        confirm.setOnClick(event -> host.done());

        var confirmInner = new UIElement().layout(layout -> {
            layout.widthPercent(100);
            layout.heightPercent(100);
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.justifyContent(AlignContent.CENTER);
            layout.gapAll(EditorWidgets.s(7));
        });

        var ring = new UIElement()
                .style(style -> style.background(EditorWidgets.circle(0x660A0C08, 0x99C9A55F)))
                .layout(layout -> {
                    layout.width(EditorWidgets.s(16));
                    layout.height(EditorWidgets.s(16));
                    layout.alignItems(AlignItems.CENTER);
                    layout.justifyContent(AlignContent.CENTER);
                });
        var ringGlyph = text("^", EditorWidgets.ACCENT_BRIGHT, 7.0F, Horizontal.CENTER);
        ringGlyph.layout(layout -> layout.height(EditorWidgets.s(8.0F)));
        ring.addChild(ringGlyph);

        var confirmLabel = EditorWidgets.label(
                host.isCreation() ? "ENTER THE WORLD" : "SAVE CHANGES",
                EditorWidgets.TEXT_LIGHT, 7.4F);
        confirmLabel.layout(layout -> layout.height(EditorWidgets.s(10.0F)));

        confirmInner.addChildren(ring, confirmLabel);
        confirm.addChild(confirmInner);

        // ---- hints ----
        var hints = new UIElement().layout(layout -> {
            layout.flex(1);
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.justifyContent(AlignContent.END);
            layout.gapAll(EditorWidgets.s(9));
        });
        hints.addChildren(
                hint("A/D", "ROTATE"),
                hint("ESC", host.isCreation() ? "SCROLL" : "CANCEL")
        );

        bar.addChildren(controls, confirm, hints);

        setHeadView(headView);
        return bar;
    }

    private UIElement hint(String key, String label) {
        var row = new UIElement().layout(layout -> {
            layout.flexDirection(FlexDirection.ROW);
            layout.alignItems(AlignItems.CENTER);
            layout.gapAll(EditorWidgets.s(4));
        });

        var keyBox = new UIElement()
                .style(style -> style.background(EditorWidgets.outline(0x330A0C08, 0x55FFFFFF, 2)))
                .layout(layout -> {
                    layout.minWidth(EditorWidgets.s(17));
                    layout.height(EditorWidgets.s(14));
                    layout.paddingHorizontal(EditorWidgets.s(2));
                    layout.alignItems(AlignItems.CENTER);
                    layout.justifyContent(AlignContent.CENTER);
                });
        var keyLabel = EditorWidgets.label(key, EditorWidgets.TEXT_LIGHT, 5.4F);
        keyLabel.layout(layout -> layout.height(EditorWidgets.s(8.0F)));
        keyBox.addChild(keyLabel);

        var text = EditorWidgets.label(label, EditorWidgets.TEXT_DIM, 6.0F);
        text.layout(layout -> layout.height(EditorWidgets.s(9.0F)));

        row.addChildren(keyBox, text);
        return row;
    }

    // =================================================================
    // STATE
    // =================================================================

    private void showTab(EditorTab tab) {
        if (tab == null || !tab.visible(data())) {
            return;
        }
        activeTab = tab;
        optionPanels.forEach((key, element) -> element.setDisplay(key == tab));
        navLabels.forEach((key, label) -> label.textStyle(style -> style
                .textColor(key == tab ? EditorWidgets.TEXT_LIGHT : EditorWidgets.TEXT_DIM)));
        navUnderlines.forEach((key, underline) -> underline.setDisplay(key == tab));

        if (activeTitle != null) {
            activeTitle.setText(tab.title());
        }
        if (activeDescription != null) {
            activeDescription.setText(tab.description());
        }
        if (emblemIcon != null) {
            emblemIcon.style(style -> style.background(EditorTextures.image(tab.icon())));
        }
        if (sheetStep != null) {
            sheetStep.setText(tab.title());
        }
        updateSideEmblems();
        tab.refresh(data());
        refreshSummary();
    }

    private void updateSideEmblems() {
        List<EditorTab> visible = visibleTabs();
        if (visible.isEmpty() || activeTab == null || prevEmblemIcon == null || nextEmblemIcon == null) {
            return;
        }
        int index = visible.indexOf(activeTab);
        if (index < 0) {
            return;
        }
        EditorTab prev = visible.get(Math.floorMod(index - 1, visible.size()));
        EditorTab next = visible.get(Math.floorMod(index + 1, visible.size()));
        prevEmblemIcon.style(style -> style.background(EditorTextures.image(prev.icon())));
        nextEmblemIcon.style(style -> style.background(EditorTextures.image(next.icon())));
    }

    private void cycleTab(int direction) {
        List<EditorTab> visible = visibleTabs();
        if (visible.isEmpty()) {
            return;
        }
        int index = activeTab == null ? 0 : visible.indexOf(activeTab);
        int next = Math.floorMod(index + direction, visible.size());
        showTab(visible.get(next));
    }

    private List<EditorTab> visibleTabs() {
        IEditor current = data();
        List<EditorTab> visible = new ArrayList<>();
        for (EditorTab tab : tabs) {
            if (tab.visible(current)) {
                visible.add(tab);
            }
        }
        return visible;
    }

    private EditorTab firstVisibleTab() {
        List<EditorTab> visible = visibleTabs();
        return visible.isEmpty() ? (tabs.isEmpty() ? null : tabs.get(0)) : visible.get(0);
    }

    private void refreshAll() {
        IEditor current = data();
        for (EditorTab tab : tabs) {
            tab.refresh(current);
        }
        navItems.forEach((key, item) -> item.setDisplay(key.visible(current)));
        if (activeTab == null || !activeTab.visible(current)) {
            EditorTab first = firstVisibleTab();
            if (first != null) {
                showTab(first);
            }
        }
        navLabels.forEach((key, label) -> label.textStyle(style -> style
                .textColor(key == activeTab ? EditorWidgets.TEXT_LIGHT : EditorWidgets.TEXT_DIM)));
        navUnderlines.forEach((key, underline) -> underline.setDisplay(key == activeTab));
        updateSideEmblems();
        refreshSummary();
    }

    private void refreshSummary() {
        if (summaryList == null) {
            return;
        }
        summaryList.clearAllChildren();
        List<Component> summary = activeTab != null ? activeTab.summary(data()) : List.of();
        if (summary.isEmpty()) {
            summaryList.addChild(text("No details", EditorWidgets.TEXT_DIM, 6.5F, Horizontal.CENTER));
            return;
        }
        for (Component line : summary) {
            var row = new UIElement().layout(layout -> {
                layout.widthPercent(100);
                layout.flexDirection(FlexDirection.ROW);
                layout.alignItems(AlignItems.CENTER);
                layout.justifyContent(AlignContent.CENTER);
                layout.gapAll(EditorWidgets.s(5));
            });
            var label = EditorWidgets.label(line.getString(), EditorWidgets.TEXT, 7.0F);
            label.layout(layout -> layout.height(EditorWidgets.s(10.0F)));
            row.addChildren(EditorWidgets.bullet(), label);
            summaryList.addChild(row);
        }
    }

    // =================================================================
    // PREVIEW CONTROLS
    // =================================================================

    public void rotatePreview(float degrees) {
        if (preview != null) {
            preview.rotate(degrees);
        }
    }

    public void resetPreviewRotation() {
        if (preview != null) {
            preview.setPreviewRot(0.0F);
        }
    }

    private void setHeadView(boolean headView) {
        this.headView = headView;
        if (preview != null) {
            preview.setHeadView(headView);
        }
        EditorWidgets.setSelected(fullBodyButton, !headView);
        EditorWidgets.setSelected(headButton, headView);
    }
}
