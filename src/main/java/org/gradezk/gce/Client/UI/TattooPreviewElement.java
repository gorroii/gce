package org.gradezk.gce.Client.UI;

import com.lowdragmc.lowdraglib2.gui.ui.UIElement;
import com.lowdragmc.lowdraglib2.gui.ui.rendering.GUIContext;
import com.mojang.blaze3d.platform.Lighting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.gradezk.gce.Client.EditorLock;
import org.gradezk.gce.Utils.SkinUtils;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Renders a cropped, nude upper body with one specific tattoo applied. Used by
 * the tattoo catalog and layer rows. The skin texture is supplied by
 * {@link SkinUtils} and temporarily overrides the local player's skin for the
 * duration of the render, so several different tattoos can be previewed at
 * once without mutating the player's actual skin.
 */
public final class TattooPreviewElement extends UIElement {

    private static final float FIT_UNITS = 0.95F;
    private static final float OFFSET_Y = 1.1F;

    private final PlayerPreviewElement rotationSource;
    private final int tattooId;
    private ResourceLocation skin;

    public TattooPreviewElement(PlayerPreviewElement rotationSource, int tattooId) {
        this.rotationSource = rotationSource;
        this.tattooId = tattooId;
    }

    public int getTattooId() {
        return tattooId;
    }

    public void setSkin(ResourceLocation skin) {
        this.skin = skin;
    }

    @Override
    public void drawBackgroundAdditional(GUIContext context) {
        if (skin == null) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        LivingEntity player = mc.player;
        GuiGraphics graphics = context.graphics;
        if (player == null || graphics == null) {
            return;
        }

        float width = getSizeWidth();
        float height = getSizeHeight();
        if (width <= 4 || height <= 4) {
            return;
        }

        float x1 = getPositionX() + 2;
        float y1 = getPositionY() + 2;
        float x2 = getPositionX() + width - 2;
        float y2 = getPositionY() + height - 2;
        float cx = (x1 + x2) * 0.5F;
        float cy = (y1 + y2) * 0.5F;

        float bodyRot = player.yBodyRot;
        float yRot = player.getYRot();
        float xRot = player.getXRot();
        float headRotO = player.yHeadRotO;
        float headRot = player.yHeadRot;

        float rotation = rotationSource == null ? 0.0F : rotationSource.getPreviewRot();

        graphics.flush();
        context.enableScissor(x1, y1, x2 - x1, y2 - y1);
        EditorLock.setPreviewRendering(true);
        SkinUtils.pushPreviewSkin(skin);
        try {
            player.yBodyRot = 180.0F + rotation;
            player.setYRot(180.0F + rotation);
            player.setXRot(0.0F);
            player.yHeadRot = 180.0F + rotation;
            player.yHeadRotO = 180.0F + rotation;

            float scale = Math.min(x2 - x1, y2 - y1) / FIT_UNITS / player.getScale();
            Vector3f offset = new Vector3f(0.0F, OFFSET_Y, 0.0F);
            Quaternionf pose = new Quaternionf().rotateZ((float) Math.PI);
            Quaternionf cameraOrientation = new Quaternionf();

            InventoryScreen.renderEntityInInventory(
                    graphics, cx, cy, scale, offset, pose, cameraOrientation, player);
        } finally {
            player.yBodyRot = bodyRot;
            player.setYRot(yRot);
            player.setXRot(xRot);
            player.yHeadRotO = headRotO;
            player.yHeadRot = headRot;

            graphics.flush();
            Lighting.setupForFlatItems();
            SkinUtils.popPreviewSkin();
            EditorLock.setPreviewRendering(false);
            context.disableScissor();
        }
    }
}
