package org.gradezk.gce.Client.UI;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.resources.ResourceLocation;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Client.EditorLock;
import org.gradezk.gce.Utils.SkinUtils;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * LDLib2 element that draws a standalone, world-less player model inside the
 * editor. The entity is only used for rendering; it is never added to the
 * client level, which is what makes the preview work while the real player has
 * not been spawned yet. The skin is composed straight from the working editor
 * data, so every change shows up immediately.
 */
public final class PlayerPreviewElement extends UIElement {

    private boolean headView;
    private float previewRot;

    @Nullable
    private RemotePlayer previewEntity;
    @Nullable
    private IEditor previewEditor;

    public PlayerPreviewElement() {
        super();
    }

    public boolean isHeadView() {
        return headView;
    }

    public void setHeadView(boolean headView) {
        this.headView = headView;
    }

    public float getPreviewRot() {
        return previewRot;
    }

    public void setPreviewRot(float previewRot) {
        this.previewRot = previewRot;
    }

    public void rotate(float degrees) {
        this.previewRot += degrees;
    }

    @Nullable
    private RemotePlayer resolvePreviewEntity(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            return null;
        }
        if (previewEntity == null || previewEntity.level() != mc.level) {
            previewEntity = new RemotePlayer(mc.level, mc.player.getGameProfile());
            previewEntity.setPos(0.0, 0.0, 0.0);
            previewEditor = null;
        }
        return previewEntity;
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        Minecraft mc = Minecraft.getInstance();
        RemotePlayer player = resolvePreviewEntity(mc);
        GuiGraphics graphics = context.graphics;
        if (player == null || mc.player == null || graphics == null) {
            return;
        }

        float width = getSizeWidth();
        float height = getSizeHeight();
        if (width <= 8 || height <= 8) {
            return;
        }

        IEditor editor = mc.player.getData(ClothesDataComponents.PLAYER_EDITOR.get());
        if (editor != previewEditor) {
            previewEditor = editor;
            player.setData(ClothesDataComponents.PLAYER_EDITOR.get(), editor);
        }

        ResourceLocation skin = SkinUtils.getOrCreateEditorPreviewSkin(editor, mc.player);
        if (skin == null) {
            return;
        }

        float x1 = getPositionX() + 4;
        float y1 = getPositionY() + 4;
        float x2 = getPositionX() + width - 4;
        float y2 = getPositionY() + height - 4;
        float cx = (x1 + x2) * 0.5F;
        float cy = (y1 + y2) * 0.5F;

        float rot = 180.0F + previewRot;
        player.yBodyRot = rot;
        player.setYRot(rot);
        player.setXRot(0.0F);
        player.yHeadRot = rot;
        player.yHeadRotO = rot;
        player.tickCount = mc.player.tickCount;

        graphics.flush();
        context.enableScissor(x1, y1, x2 - x1, y2 - y1);
        EditorLock.setPreviewRendering(true);
        SkinUtils.pushPreviewSkin(skin);
        try {
            float fitUnits = headView ? 1.0F : 2.3F;
            float offsetY = headView ? 1.75F : 0.9F;
            float scale = Math.min(x2 - x1, y2 - y1) / fitUnits / player.getScale();

            Vector3f offset = new Vector3f(0.0F, offsetY, 0.0F);
            Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI);
            Quaternionf cameraOrientation = new Quaternionf();

            InventoryScreen.renderEntityInInventory(
                    graphics, cx, cy, scale, offset, rotation, cameraOrientation, player);
        } finally {
            graphics.flush();
            Lighting.setupForFlatItems();
            SkinUtils.popPreviewSkin();
            EditorLock.setPreviewRendering(false);
            context.disableScissor();
        }
    }
}
