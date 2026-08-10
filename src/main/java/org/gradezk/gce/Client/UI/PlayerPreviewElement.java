package org.gradezk.gce.Client.UI;

import com.mojang.blaze3d.vertex.PoseStack;
import com.sighs.apricityui.init.Document;
import com.sighs.apricityui.init.Element;
import com.sighs.apricityui.registry.annotation.ElementRegister;
import com.sighs.apricityui.render.Base;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import org.joml.Quaternionf;
import org.joml.Vector3f;

@ElementRegister(PlayerPreviewElement.TAG_NAME)
public final class PlayerPreviewElement extends Element {
    public static final String TAG_NAME = "gce-player-preview";

    private boolean headView = false;
    private float previewRot = 0.0F;

    public PlayerPreviewElement(Document document) {
        super(document, TAG_NAME);
    }

    @Override
    protected void onInitFromDom(Element origin) {
        String view = getAttribute("view");
        if ("head".equalsIgnoreCase(view)) {
            headView = true;
        }
        String rotStr = getAttribute("rot");
        if (rotStr != null && !rotStr.isEmpty()) {
            try {
                previewRot = Float.parseFloat(rotStr);
            } catch (NumberFormatException ignored) {
            }
        }
    }

    public void setHeadView(boolean headView) {
        this.headView = headView;
    }

    public void setPreviewRot(float previewRot) {
        this.previewRot = previewRot;
    }

    @Override
    public void drawPhase(PoseStack poseStack, Base.RenderPhase phase) {
        if (phase != Base.RenderPhase.BODY) {
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc == null || mc.player == null) {
            return;
        }

        DOMRect rect = getBoundingClientRect();
        if (rect == null) return;

        int x = (int) rect.x;
        int y = (int) rect.y;
        int w = (int) rect.width;
        int h = (int) rect.height;

        if (w <= 0 || h <= 0) {
            return;
        }

        int pad = 10;
        int x1 = x + pad;
        int y1 = y + pad + 14;
        int x2 = x + w - pad;
        int y2 = y + h - pad;

        if (x2 <= x1 || y2 <= y1) {
            return;
        }

        Player player = mc.player;
        GuiGraphics graphics = new GuiGraphics(mc, mc.renderBuffers().bufferSource());

        mc.getProfiler().push("gce_player_preview");
        org.gradezk.gce.Client.EditorLock.setPreviewRendering(true);
        try {
            float cx = (x1 + x2) / 2.0F;
            float cy = (y1 + y2) / 2.0F;

            graphics.enableScissor(x1, y1, x2, y2);

            float yBody = player.yBodyRot;
            float yRot = player.getYRot();
            float xRot = player.getXRot();
            float yHeadO = player.yHeadRotO;
            float yHead = player.yHeadRot;

            player.yBodyRot = 180.0F + previewRot;
            player.setYRot(180.0F + previewRot);
            player.setXRot(0.0F);
            player.yHeadRot = 180.0F + previewRot;
            player.yHeadRotO = 180.0F + previewRot;

            float fitUnits = headView ? 1.0F : 2.3F;
            float offsetY = headView ? 1.75F : 0.9F;

            float scale = Math.min((float) (x2 - x1), (float) (y2 - y1)) / fitUnits / player.getScale();
            Vector3f offset = new Vector3f(0.0F, offsetY, 0.0F);
            Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI);
            Quaternionf pitch = new Quaternionf();

            InventoryScreen.renderEntityInInventory(graphics, cx, cy, scale, offset, rot, pitch, player);

            player.yBodyRot = yBody;
            player.setYRot(yRot);
            player.setXRot(xRot);
            player.yHeadRotO = yHeadO;
            player.yHeadRot = yHead;

            graphics.disableScissor();
        } finally {
            org.gradezk.gce.Client.EditorLock.setPreviewRendering(false);
        }
        mc.getProfiler().pop();
    }
}