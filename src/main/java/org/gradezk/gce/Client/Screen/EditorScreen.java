package org.gradezk.gce.Client.Screen;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.AttachmentData.TattooLayer;
import org.gradezk.gce.Client.EditorLock;
import org.gradezk.gce.Network.Packets.UpdateEditorPacket;
import org.gradezk.gce.Utils.SkinUtils;
import org.gradezk.gce.gcemod;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/**
 * Character editor in the style of Cyberpunk 2077: full-screen dark UI with a
 * large live preview (full body or head close-up) on the left and a single
 * scrollable panel on the right that lists every section with its features
 * inline. While open the local player is protected and hidden in the world.
 */
public class EditorScreen extends Screen {

    public enum Section {
        BASIC("BASIC"),
        SKIN("SKIN"),
        HAIR("HAIR"),
        FACE("FACE"),
        TATTOOS("TATTOOS");

        public final String label;

        Section(String label) {
            this.label = label;
        }
    }

    // ---- Limits ----
    private static final int MAX_HAIR_STYLES = 20;
    private static final int MAX_FACIAL_HAIR = 10;
    private static final int TATTOO_CATALOG_SIZE = 6;

    // ---- Preset skin tones (light -> dark) ----
    private static final int[] SKIN_TONES = {
            0xF8D8B8, 0xF0C8A0, 0xE7B98B, 0xD9A97E, 0xCB9B70,
            0xBC8B5F, 0xA9774A, 0x8F5F38, 0x774A29, 0x59351C
    };

    // ---- CP2077-inspired palette (dark + gold) ----
    private static final int COLOR_BG        = 0xC8000000;
    private static final int COLOR_PANEL     = 0xFF1C1C1C;
    private static final int COLOR_PANEL_2   = 0xFF262626;
    private static final int COLOR_EDGE      = 0xFF5A5A5A;
    private static final int COLOR_EDGE_HI   = 0xFF8A8A8A;
    private static final int COLOR_ACCENT    = 0xFFF6E25C;
    private static final int COLOR_TEXT      = 0xFFF0F0F0;
    private static final int COLOR_TEXT_DIM  = 0xFFB4B4B4;
    private static final int COLOR_ROW_HOVER = 0xFF303030;
    private static final int COLOR_SEPARATOR = 0xFF3C3C3C;

    // ---- Working state ----
    private IEditor workingData;
    private final IEditor originalData;
    private boolean finished = false;

    // ---- UI state ----
    private boolean headView = false;
    private boolean catalogOpen = false;
    private float previewRot = 0.0F;
    private int scroll = 0;
    private int lastMouseX = 0;
    private int lastMouseY = 0;

    private final ColorPickerWidget pickerHair;
    private final ColorPickerWidget pickerEye;

    private final boolean[] tattooExists = new boolean[TATTOO_CATALOG_SIZE];

    // ---- Layout (recomputed every frame) ----
    private int previewX, previewY, previewW, previewH;
    private int optsX, optsY, optsW, optsH;
    private int barY, barH;

    // ---- Click regions, rebuilt every frame ----
    private record Region(int x, int y, int w, int h, Runnable action) {}

    private final List<Region> regions = new ArrayList<>();
    private int catalogRegionStart = 0;

    public EditorScreen() {
        super(Component.literal("Character Editor"));

        var player = Minecraft.getInstance().player;
        this.originalData = player != null
                ? player.getData(ClothesDataComponents.PLAYER_EDITOR.get())
                : IEditor.DEFAULT;
        this.workingData = this.originalData;

        this.pickerHair = new ColorPickerWidget(0, 0, c -> applyChange(workingData.withHairColor(c)));
        this.pickerEye  = new ColorPickerWidget(0, 0, c -> applyChange(workingData.withEyeColor(c)));
    }

    // =================================================================
    // INIT
    // =================================================================

    @Override
    protected void init() {
        Minecraft mc = Minecraft.getInstance();
        for (int i = 0; i < TATTOO_CATALOG_SIZE; i++) {
            tattooExists[i] = mc.getResourceManager()
                    .getResource(tattooTexture(i)).isPresent();
        }

        pickerHair.setColor(workingData.getHairColor());
        pickerEye.setColor(workingData.getEyeColor());

        addRenderableWidget(pickerHair);
        addRenderableWidget(pickerEye);

        EditorLock.open();
    }

    // =================================================================
    // STATE
    // =================================================================

    private void applyChange(IEditor newData) {
        this.workingData = newData;

        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.setData(ClothesDataComponents.PLAYER_EDITOR.get(), newData);
            SkinUtils.invalidateCache(player.getUUID());
        }
    }

    private void onFinish() {
        finished = true;
        EditorLock.close();

        IEditor finalData = workingData.withDone(true);

        PacketDistributor.sendToServer(new UpdateEditorPacket(finalData));

        var player = Minecraft.getInstance().player;
        if (player != null) {
            player.setData(ClothesDataComponents.PLAYER_EDITOR.get(), finalData);
            SkinUtils.invalidateCache(player.getUUID());
        }

        Minecraft.getInstance().setScreen(null);
    }

    @Override
    public void onClose() {
        EditorLock.close();
        if (!finished) {
            var player = Minecraft.getInstance().player;
            if (player != null) {
                player.setData(
                        ClothesDataComponents.PLAYER_EDITOR.get(),
                        originalData
                );
                SkinUtils.invalidateCache(player.getUUID());
            }
        }
        super.onClose();
    }

    @Override
    public void removed() {
        EditorLock.close();
    }

    // =================================================================
    // BACKGROUND / RENDER
    // =================================================================

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        resetGuiRenderState();
        graphics.fill(0, 0, this.width, this.height, COLOR_BG);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        resetGuiRenderState();
        renderBackground(graphics, mouseX, mouseY, partialTick);

        lastMouseX = mouseX;
        lastMouseY = mouseY;

        computeLayout();
        regions.clear();
        catalogRegionStart = 0;

        // Hovering the HAIR or FACE section in the list switches the preview
        // to a head close-up; other sections fall back to full body.
        if (!catalogOpen) {
            Section hovered = hoveredListSection();
            if (hovered != null) {
                headView = (hovered == Section.HAIR || hovered == Section.FACE);
            }
        }

        drawTitle(graphics);

        // ---- Preview panel ----
        drawPanel(graphics, previewX, previewY, previewW, previewH);
        drawCornerAccents(graphics, previewX, previewY, previewW, previewH);
        graphics.drawString(this.font, "PREVIEW", previewX + 10, previewY + 8, COLOR_TEXT_DIM, true);
        graphics.drawString(this.font, headView ? "HEAD" : "FULL BODY",
                previewX + previewW - 72, previewY + 8, COLOR_ACCENT, true);

        renderPlayerPreview(graphics);
        resetGuiRenderState();

        drawBigList(graphics);
        drawBottomBar(graphics);

        if (catalogOpen) {
            graphics.fill(0, 0, this.width, this.height, 0x55000000);
            catalogRegionStart = regions.size();
            drawCatalog(graphics);
        }

        resetGuiRenderState();
        super.render(graphics, mouseX, mouseY, partialTick);
        resetGuiRenderState();
    }

    private static void resetGuiRenderState() {
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        Lighting.setupForFlatItems();
    }

    // =================================================================
    // LAYOUT
    // =================================================================

    private void computeLayout() {
        int pad = 16;
        int titleH = 60;
        barH = 66;
        barY = this.height - barH;

        previewX = pad;
        previewY = titleH + 4;
        previewW = Math.min((int) (this.width * 0.42f), 560);
        previewH = barY - previewY - 10;

        optsX = previewX + previewW + 12;
        optsW = Math.max(300, this.width - optsX - pad);
        optsY = previewY;
        optsH = previewH;
    }

    // =================================================================
    // TITLE
    // =================================================================

    private void drawTitle(GuiGraphics graphics) {
        graphics.pose().pushPose();
        graphics.pose().scale(1.7f, 1.7f, 1.0f);
        graphics.drawString(this.font, "CHARACTER EDITOR",
                (int) (previewX / 1.7f), (int) (10 / 1.7f), COLOR_TEXT, true);
        graphics.pose().popPose();
        graphics.fill(previewX, 36, previewX + 160, 37, COLOR_ACCENT);
        graphics.drawString(this.font, "GCE // CUSTOMIZATION",
                previewX + 172, 30, COLOR_TEXT_DIM, true);
    }

    // =================================================================
    // PREVIEW
    // =================================================================

    private void renderPlayerPreview(GuiGraphics graphics) {
        var player = Minecraft.getInstance().player;
        if (player == null) return;

        int x1 = previewX + 10;
        int y1 = previewY + 24;
        int x2 = previewX + previewW - 10;
        int y2 = previewY + previewH - 8;

        // The preview is rendered through PlayerRenderer, which fires
        // RenderPlayerEvent.Pre. Mark it so EditorPlayerHandler does not
        // hide the preview like it hides the in-world player.
        EditorLock.setPreviewRendering(true);
        try {
            if (headView) {
                // Head close-up, camera pulled back a bit: the box fits ~1
                // block, so the head occupies ~70% of the width with margin.
                renderPlayerInBox(graphics, x1, y1, x2, y2, player, 1.0F, 1.75F);
            } else {
                // Full body, vertically centered with headroom so nothing clips.
                renderPlayerInBox(graphics, x1, y1, x2, y2, player, 2.3F, 0.9F);
            }
        } finally {
            EditorLock.setPreviewRendering(false);
        }
    }

    /**
     * Custom mirror of vanilla's InventoryScreen portrait logic that fits a
     * given world-height into the box and centers the entity at an arbitrary
     * offset, enabling both full-body and head-only views. The pose is static
     * (front-facing, no mouse tracking) so the preview never clips or slides.
     */
    private void renderPlayerInBox(GuiGraphics graphics, int x1, int y1, int x2, int y2,
                                   LivingEntity entity, float fitUnits, float offsetY) {
        float cx = (float) (x1 + x2) / 2.0F;
        float cy = (float) (y1 + y2) / 2.0F;

        graphics.enableScissor(x1, y1, x2, y2);

        float yBody = entity.yBodyRot;
        float yRot = entity.getYRot();
        float xRot = entity.getXRot();
        float yHeadO = entity.yHeadRotO;
        float yHead = entity.yHeadRot;

        entity.yBodyRot = 180.0F + previewRot;
        entity.setYRot(180.0F + previewRot);
        entity.setXRot(0.0F);
        entity.yHeadRot = 180.0F + previewRot;
        entity.yHeadRotO = 180.0F + previewRot;

        float scale = Math.min((float) (x2 - x1), (float) (y2 - y1)) / fitUnits / entity.getScale();
        Vector3f offset = new Vector3f(0.0F, offsetY, 0.0F);
        Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI);
        Quaternionf pitch = new Quaternionf();

        InventoryScreen.renderEntityInInventory(graphics, cx, cy, scale, offset, rot, pitch, entity);

        entity.yBodyRot = yBody;
        entity.setYRot(yRot);
        entity.setXRot(xRot);
        entity.yHeadRotO = yHeadO;
        entity.yHeadRot = yHead;

        graphics.disableScissor();
    }

    // =================================================================
    // BIG LIST (sections + features, one scrollable column)
    // =================================================================

    private void drawBigList(GuiGraphics graphics) {
        drawPanel(graphics, optsX, optsY, optsW, optsH);
        graphics.drawString(this.font, "CUSTOMIZATION", optsX + 10, optsY + 9, COLOR_ACCENT, true);
        graphics.fill(optsX + 10, optsY + 24,
                optsX + 10 + Math.min(150, this.font.width("CUSTOMIZATION") + 30),
                optsY + 25, COLOR_ACCENT);
        graphics.fill(optsX + 8, optsY + 32, optsX + optsW - 8, optsY + 33, COLOR_SEPARATOR);

        int windowY = optsY + 34;
        int windowEnd = optsY + optsH - 4;
        int windowH = windowEnd - windowY;
        int contentH = listContentHeight();

        scroll = Mth.clamp(scroll, 0, Math.max(0, contentH - windowH));

        pickerHair.visible = false;
        pickerEye.visible = false;
        if (catalogOpen) {
            pickerHair.visible = false;
            pickerEye.visible = false;
        }

        graphics.enableScissor(optsX + 4, windowY, optsX + optsW - 10, windowEnd);
        int y = windowY - scroll;
        for (Section s : Section.values()) {
            y = drawSectionBlock(graphics, s, y);
        }
        graphics.disableScissor();

        if (contentH > windowH) {
            int sbW = 3;
            int barH = Math.max(24, windowH * windowH / contentH);
            int barY = windowY + (windowH - barH) * scroll / (contentH - windowH);
            graphics.fill(optsX + optsW - sbW - 1, windowY, optsX + optsW - sbW, windowEnd, COLOR_SEPARATOR);
            graphics.fill(optsX + optsW - sbW - 1, barY, optsX + optsW - sbW, barY + barH, COLOR_ACCENT);
        }
    }

    private int listContentHeight() {
        int total = 0;
        for (Section s : Section.values()) {
            total += sectionBlockHeight(s);
        }
        return total;
    }

    /** Section under the mouse within the list, or null when not over it. */
    private Section hoveredListSection() {
        if (lastMouseX < optsX || lastMouseX >= optsX + optsW) return null;
        int windowY = optsY + 34;
        int windowEnd = optsY + optsH - 4;
        if (lastMouseY < windowY || lastMouseY >= windowEnd) return null;

        int y = windowY - scroll;
        for (Section s : Section.values()) {
            int h = sectionBlockHeight(s);
            if (lastMouseY >= y && lastMouseY < y + h) return s;
            y += h;
        }
        return null;
    }

    private int sectionBlockHeight(Section s) {
        switch (s) {
            case BASIC:   return 74;
            case SKIN:    return 92;
            case HAIR:    return 332;
            case FACE:    return 176;
            case TATTOOS: return 90 + workingData.getTattoos().size() * 30;
            default:      return 74;
        }
    }

    private int drawSectionBlock(GuiGraphics graphics, Section s, int y) {
        int h = sectionBlockHeight(s);

        graphics.fill(optsX + 10, y + 4, optsX + 13, y + 20, COLOR_ACCENT);
        graphics.drawString(this.font, s.label, optsX + 20, y + 6, COLOR_TEXT, true);
        graphics.fill(optsX + 10, y + 24, optsX + optsW - 10, y + 25, COLOR_SEPARATOR);

        int c = y + 26;
        switch (s) {
            case BASIC   -> drawGenderContent(graphics, c);
            case SKIN    -> drawSkinContent(graphics, c);
            case HAIR    -> drawHairContent(graphics, c);
            case FACE    -> drawFaceContent(graphics, c);
            case TATTOOS -> drawTattoosContent(graphics, c);
        }
        return y + h;
    }

    private void drawGenderContent(GuiGraphics graphics, int c) {
        graphics.drawString(this.font, "GENDER", optsX + 16, c + 2, COLOR_TEXT, true);

        int bw = 120;
        int bh = 30;
        int y = c + 18;

        drawButton(graphics, optsX + 16, y, bw, bh, "MALE", workingData.isMale(),
                () -> applyChange(workingData.withGender("male")));
        drawButton(graphics, optsX + optsW - 16 - bw, y, bw, bh, "FEMALE", workingData.isFemale(),
                () -> applyChange(workingData.withGender("female")));
    }

    private void drawSkinContent(GuiGraphics graphics, int c) {
        graphics.drawString(this.font, "SKIN TONE", optsX + 16, c + 2, COLOR_TEXT, true);

        int s = 24;
        int gap = 5;
        int sy = c + 20;
        int sx = optsX + 16;
        int current = workingData.getSkinColor();

        for (int i = 0; i < SKIN_TONES.length; i++) {
            int tone = SKIN_TONES[i];
            int x = sx + i * (s + gap);
            boolean selected = (tone & 0xFFFFFF) == (current & 0xFFFFFF);
            boolean hovered = inside(lastMouseX, lastMouseY, x, sy, s, s);

            graphics.fill(x, sy, x + s, sy + s, 0xFF000000 | tone);
            int border = selected ? COLOR_ACCENT : (hovered ? COLOR_EDGE_HI : COLOR_EDGE);
            graphics.fill(x, sy, x + s, sy + 1, border);
            graphics.fill(x, sy + s - 1, x + s, sy + s, border);
            graphics.fill(x, sy, x + 1, sy + s, border);
            graphics.fill(x + s - 1, sy, x + s, sy + s, border);

            if (selected) {
                graphics.fill(x + 4, sy + 4, x + s - 4, sy + s - 4, COLOR_ACCENT);
            }

            int toneColor = tone;
            regions.add(new Region(x, sy, s, s, () -> applyChange(workingData.withSkinColor(toneColor))));
        }

        graphics.drawString(this.font, String.format("CURRENT: #%06X", current & 0xFFFFFF),
                optsX + 16, sy + s + 4, COLOR_TEXT_DIM, true);
    }

    private void drawHairContent(GuiGraphics graphics, int c) {
        drawStepperRow(graphics, c, "HAIR STYLE", workingData.getHair(),
                () -> applyChange(workingData
                        .withOldHair(workingData.getHair())
                        .withHair((workingData.getHair() - 1 + MAX_HAIR_STYLES) % MAX_HAIR_STYLES)),
                () -> applyChange(workingData
                        .withOldHair(workingData.getHair())
                        .withHair((workingData.getHair() + 1) % MAX_HAIR_STYLES)));

        drawStepperRow(graphics, c + 52, "FACIAL HAIR", workingData.getFacialHair(),
                () -> applyChange(workingData
                        .withFacialHair((workingData.getFacialHair() - 1 + MAX_FACIAL_HAIR) % MAX_FACIAL_HAIR)),
                () -> applyChange(workingData
                        .withFacialHair((workingData.getFacialHair() + 1) % MAX_FACIAL_HAIR)));

        graphics.drawString(this.font, "HAIR COLOR", optsX + 16, c + 158, COLOR_TEXT, true);
        int py = c + 172;
        pickerHair.setPosition(optsX + 16, py);
        pickerHair.setColor(workingData.getHairColor());
        pickerHair.visible = fullyInsideWindow(py, ColorPickerWidget.WIDGET_H);
    }

    private void drawFaceContent(GuiGraphics graphics, int c) {
        graphics.drawString(this.font, "EYE COLOR", optsX + 16, c + 2, COLOR_TEXT, true);
        int py = c + 16;
        pickerEye.setPosition(optsX + 16, py);
        pickerEye.setColor(workingData.getEyeColor());
        pickerEye.visible = fullyInsideWindow(py, ColorPickerWidget.WIDGET_H);
    }

    private void drawStepperRow(GuiGraphics graphics, int y, String label, int value,
                                Runnable dec, Runnable inc) {
        graphics.drawString(this.font, label, optsX + 16, y + 6, COLOR_TEXT, true);

        int bw = 30;
        int bh = 24;
        int bx = optsX + optsW - 10 - bw - 44 - bw;

        drawMiniButton(graphics, bx, y + 18, bw, bh, "<", true, dec);
        graphics.drawCenteredString(this.font, String.valueOf(value),
                bx + bw + 22, y + 25, COLOR_TEXT);
        drawMiniButton(graphics, bx + bw + 44, y + 18, bw, bh, ">", true, inc);

        graphics.fill(optsX + 14, y + 48, optsX + optsW - 14, y + 49, COLOR_SEPARATOR);
    }

    private void drawTattoosContent(GuiGraphics graphics, int c) {
        drawButton(graphics, optsX + 16, c + 4, optsW - 32, 30, "+ ADD TATTOO", false,
                () -> catalogOpen = true);

        List<TattooLayer> list = workingData.getTattoos();
        graphics.drawString(this.font, "LAYERS (" + list.size() + ")",
                optsX + 16, c + 40, COLOR_TEXT_DIM, true);

        int ry = c + 54;
        for (int i = 0; i < list.size(); i++) {
            drawTattooRow(graphics, i, list.get(i), list.size(), ry);
            ry += 30;
        }
    }

    private void drawTattooRow(GuiGraphics graphics, int idx, TattooLayer layer, int listSize, int y) {
        int rowH = 30;

        if (inside(lastMouseX, lastMouseY, optsX + 16, y, optsW - 32, rowH - 4)) {
            graphics.fill(optsX + 16, y, optsX + optsW - 16, y + rowH - 4, COLOR_ROW_HOVER);
        }

        graphics.drawString(this.font, "#" + idx, optsX + 22, y + 9, COLOR_TEXT_DIM, true);

        int tx = optsX + 50;
        int ty = y + 4;
        graphics.fill(tx - 1, ty - 1, tx + 22, ty + 21, COLOR_EDGE);
        graphics.fill(tx, ty, tx + 21, ty + 20, COLOR_PANEL_2);
        if (layer.id() >= 0 && layer.id() < tattooExists.length && tattooExists[layer.id()]) {
            graphics.blit(tattooTexture(layer.id()), tx + 1, ty + 1, 19, 18, 0.0F, 0.0F, 64, 64, 64, 64);
        } else {
            graphics.drawString(this.font, String.valueOf(layer.id()),
                    tx + 7, ty + 6, COLOR_TEXT_DIM, true);
        }

        graphics.drawString(this.font, "TATTOO " + layer.id(),
                optsX + 80, y + 9, COLOR_TEXT, true);

        int bw = 22;
        int bh = rowH - 8;
        int upX = optsX + optsW - 16 - bw * 3 - 6;
        boolean canUp = idx > 0;
        boolean canDown = idx < listSize - 1;

        drawMiniButton(graphics, upX, y + 2, bw, bh, "^", canUp, () -> moveTattooUp(idx));
        drawMiniButton(graphics, upX + bw + 3, y + 2, bw, bh, "v", canDown, () -> moveTattooDown(idx));
        drawMiniButton(graphics, upX + (bw + 3) * 2, y + 2, bw, bh, "X", true, () -> removeTattoo(idx));

        graphics.fill(optsX + 14, y + rowH - 1, optsX + optsW - 14, y + rowH, COLOR_SEPARATOR);
    }

    private boolean fullyInsideWindow(int y, int h) {
        int windowY = optsY + 34;
        int windowEnd = optsY + optsH - 4;
        return y >= windowY && y + h <= windowEnd;
    }

    private void moveTattooUp(int idx) {
        List<TattooLayer> list = new ArrayList<>(workingData.getTattoos());
        if (idx <= 0 || idx >= list.size()) return;
        TattooLayer tmp = list.get(idx);
        list.set(idx, list.get(idx - 1));
        list.set(idx - 1, tmp);
        applyChange(workingData.withTattoos(list));
    }

    private void moveTattooDown(int idx) {
        List<TattooLayer> list = new ArrayList<>(workingData.getTattoos());
        if (idx < 0 || idx >= list.size() - 1) return;
        TattooLayer tmp = list.get(idx);
        list.set(idx, list.get(idx + 1));
        list.set(idx + 1, tmp);
        applyChange(workingData.withTattoos(list));
    }

    private void removeTattoo(int idx) {
        List<TattooLayer> list = new ArrayList<>(workingData.getTattoos());
        if (idx < 0 || idx >= list.size()) return;
        list.remove(idx);
        applyChange(workingData.withTattoos(list));
    }

    private void drawCatalog(GuiGraphics graphics) {
        int x = optsX;
        int y = optsY;
        int w = optsW;
        int h = optsH;

        graphics.fill(x, y, x + w, y + h, COLOR_PANEL);
        graphics.fill(x, y, x + w, y + 1, COLOR_EDGE_HI);
        graphics.fill(x, y + h - 1, x + w, y + h, COLOR_EDGE_HI);
        graphics.fill(x, y, x + 1, y + h, COLOR_EDGE_HI);
        graphics.fill(x + w - 1, y, x + w, y + h, COLOR_EDGE_HI);

        graphics.drawString(this.font, "SELECT TATTOO", x + 10, y + 8, COLOR_ACCENT, true);
        graphics.drawString(this.font, "CLICK TO ADD",
                x + w - 10 - this.font.width("CLICK TO ADD"), y + 10, COLOR_TEXT_DIM, true);
        graphics.fill(x + 8, y + 22, x + w - 8, y + 23, COLOR_SEPARATOR);

        int cell = 52;
        int gap = 10;
        int pad = 14;
        int cols = Math.max(1, (w - pad * 2 + gap) / (cell + gap));

        for (int id = 0; id < TATTOO_CATALOG_SIZE; id++) {
            int cx = x + pad + (id % cols) * (cell + gap);
            int cy = y + 34 + (id / cols) * (cell + gap);
            boolean hovered = inside(lastMouseX, lastMouseY, cx, cy, cell, cell);

            graphics.fill(cx, cy, cx + cell, cy + cell, COLOR_PANEL_2);
            int border = hovered ? COLOR_ACCENT : COLOR_EDGE_HI;
            graphics.fill(cx, cy, cx + cell, cy + 1, border);
            graphics.fill(cx, cy + cell - 1, cx + cell, cy + cell, border);
            graphics.fill(cx, cy, cx + 1, cy + cell, border);
            graphics.fill(cx + cell - 1, cy, cx + cell, cy + cell, border);

            if (tattooExists[id]) {
                graphics.blit(tattooTexture(id), cx + 8, cy + 8, cell - 16, cell - 16, 0.0F, 0.0F, 64, 64, 64, 64);
            } else {
                graphics.drawCenteredString(this.font, String.valueOf(id),
                        cx + cell / 2, cy + cell / 2 - 4, COLOR_TEXT_DIM);
            }
            graphics.drawCenteredString(this.font, "TATTOO " + id,
                    cx + cell / 2, cy + cell - 10, COLOR_TEXT);

            int tattooId = id;
            regions.add(new Region(cx, cy, cell, cell, () -> addTattoo(tattooId)));
        }

        drawButton(graphics, x + w / 2 - 60, y + h - 44, 120, 30, "CANCEL", false,
                () -> catalogOpen = false);
    }

    private void addTattoo(int id) {
        List<TattooLayer> list = new ArrayList<>(workingData.getTattoos());
        list.add(new TattooLayer(id));
        applyChange(workingData.withTattoos(list));
        catalogOpen = false;
    }

    private static ResourceLocation tattooTexture(int id) {
        return ResourceLocation.fromNamespaceAndPath(
                gcemod.MODID, "textures/entity/player/tattoo/" + id + ".png");
    }

    // =================================================================
    // BOTTOM BAR
    // =================================================================

    private void drawBottomBar(GuiGraphics graphics) {
        graphics.fill(0, barY, this.width, barY + 1, COLOR_SEPARATOR);

        int hintCenter = (previewX + 256 + this.width - 150) / 2;
        graphics.drawCenteredString(this.font,
                "A / D - ROTATE   |   MOUSE WHEEL - SCROLL   |   ESC - CANCEL",
                hintCenter, barY + 40, COLOR_TEXT_DIM);

        graphics.drawString(this.font, "HOVER HAIR / FACE - HEAD CLOSE-UP",
                previewX + 10, previewY + previewH - 12, COLOR_TEXT_DIM, true);

        drawButton(graphics, previewX, barY + 10, 124, 28, "FULL BODY", !headView,
                () -> headView = false);
        drawButton(graphics, previewX + 132, barY + 10, 124, 28, "HEAD", headView,
                () -> headView = true);

        drawButton(graphics, this.width - 150, barY + 6, 134, 40, "DONE", false, this::onFinish);
    }

    // =================================================================
    // DRAWING HELPERS
    // =================================================================

    private void drawPanel(GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + w, y + h, COLOR_PANEL);
        graphics.fill(x, y, x + w, y + 1, COLOR_EDGE);
        graphics.fill(x, y + h - 1, x + w, y + h, COLOR_EDGE);
        graphics.fill(x, y, x + 1, y + h, COLOR_EDGE);
        graphics.fill(x + w - 1, y, x + w, y + h, COLOR_EDGE);
    }

    private void drawCornerAccents(GuiGraphics graphics, int x, int y, int w, int h) {
        graphics.fill(x, y, x + 10, y + 2, COLOR_ACCENT);
        graphics.fill(x, y, x + 2, y + 10, COLOR_ACCENT);
        graphics.fill(x + w - 10, y, x + w, y + 2, COLOR_ACCENT);
        graphics.fill(x + w - 2, y, x + w, y + 10, COLOR_ACCENT);
        graphics.fill(x, y + h - 2, x + 10, y + h, COLOR_ACCENT);
        graphics.fill(x, y + h - 10, x + 2, y + h, COLOR_ACCENT);
        graphics.fill(x + w - 10, y + h - 2, x + w, y + h, COLOR_ACCENT);
        graphics.fill(x + w - 2, y + h - 10, x + w, y + h, COLOR_ACCENT);
    }

    private void drawButton(GuiGraphics graphics, int x, int y, int w, int h,
                            String label, boolean selected, Runnable action) {
        boolean hovered = inside(lastMouseX, lastMouseY, x, y, w, h);

        int border = selected ? COLOR_ACCENT : (hovered ? COLOR_EDGE_HI : COLOR_EDGE);
        int text = selected ? COLOR_ACCENT : (hovered ? COLOR_TEXT : COLOR_TEXT_DIM);

        graphics.fill(x, y, x + w, y + h, selected || hovered ? COLOR_ROW_HOVER : COLOR_PANEL_2);
        graphics.fill(x, y, x + w, y + 1, border);
        graphics.fill(x, y + h - 1, x + w, y + h, border);
        graphics.fill(x, y, x + 1, y + h, border);
        graphics.fill(x + w - 1, y, x + w, y + h, border);
        graphics.drawCenteredString(this.font, label,
                x + w / 2, y + (h - this.font.lineHeight) / 2, text);

        regions.add(new Region(x, y, w, h, action));
    }

    private void drawMiniButton(GuiGraphics graphics, int x, int y, int w, int h,
                                String label, boolean enabled, Runnable action) {
        boolean hovered = enabled && inside(lastMouseX, lastMouseY, x, y, w, h);

        int border = enabled ? (hovered ? COLOR_ACCENT : COLOR_EDGE_HI) : 0xFF262626;
        int text = enabled ? (hovered ? COLOR_ACCENT : COLOR_TEXT_DIM) : 0xFF3F3F3F;

        graphics.fill(x, y, x + w, y + h, hovered ? COLOR_ROW_HOVER : COLOR_PANEL_2);
        graphics.fill(x, y, x + w, y + 1, border);
        graphics.fill(x, y + h - 1, x + w, y + h, border);
        graphics.fill(x, y, x + 1, y + h, border);
        graphics.fill(x + w - 1, y, x + w, y + h, border);
        graphics.drawCenteredString(this.font, label,
                x + w / 2, y + (h - this.font.lineHeight) / 2, text);

        if (enabled) {
            regions.add(new Region(x, y, w, h, action));
        }
    }

    private boolean inside(int mouseX, int mouseY, int x, int y, int w, int h) {
        return mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h;
    }

    // =================================================================
    // INPUT
    // =================================================================

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_A) {
            previewRot -= 15.0F;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_D) {
            previewRot += 15.0F;
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_R) {
            previewRot = 0.0F;
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }

        if (button == 0) {
            int start = catalogOpen ? catalogRegionStart : 0;
            for (int i = start; i < regions.size(); i++) {
                Region r = regions.get(i);
                if (mouseX >= r.x && mouseX < r.x + r.w
                        && mouseY >= r.y && mouseY < r.y + r.h) {
                    r.action.run();
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount)) {
            return true;
        }
        if (catalogOpen) {
            return false;
        }
        int windowY = optsY + 34;
        int windowEnd = optsY + optsH - 4;
        if (mouseX >= optsX && mouseX < optsX + optsW
                && mouseY >= windowY && mouseY < windowEnd) {
            int contentH = listContentHeight();
            scroll = Mth.clamp(scroll - (int) verticalAmount * 12, 0,
                    Math.max(0, contentH - (windowEnd - windowY)));
            return true;
        }
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
