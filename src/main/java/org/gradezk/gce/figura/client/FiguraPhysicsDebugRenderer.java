package org.gradezk.gce.figura.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.gradezk.gce.figura.model.FiguraModelPart;
import org.gradezk.gce.figura.parsers.FiguraAvatar;
import org.gradezk.gce.figura.physics.PhysBone;
import org.gradezk.gce.figura.physics.PhysBoneCollider;
import org.gradezk.gce.figura.physics.PhysBoneManager;
import org.gradezk.gce.gcemod;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;
import org.joml.Vector3f;

import java.util.List;
import java.util.Locale;

/**
 * F3 hitbox/debug view for Figura physics.
 *
 * <p>Only draws while the vanilla F3 debug screen is open. For the local
 * player it shows:</p>
 * <ul>
 *   <li>every simulated bone as a line from its pivot to its current tip
 *       (green = free, red = collided);</li>
 *   <li>a small cross at each bone tip;</li>
 *   <li>every Physbone collider box (cyan = generated player body collider,
 *       magenta = collider from the model).</li>
 * </ul>
 */
@EventBusSubscriber(modid = gcemod.MODID, value = Dist.CLIENT)
public final class FiguraPhysicsDebugRenderer {

    private FiguraPhysicsDebugRenderer() {
    }

    /** Adds the blue "physics ms" line to the vanilla F3 text. */
    @SubscribeEvent
    public static void onDebugText(CustomizeGuiOverlayEvent.DebugText event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }
        double millis = 0.0;
        for (FiguraAvatar layer : FiguraAvatarRegistry.getModel(mc.player)
                .getRenderLayers(mc.player)) {
            PhysBoneManager physics = layer.getPhysics();
            if (physics != null) {
                millis += physics.getLastStepMillis();
            }
        }
        event.getLeft().add(ChatFormatting.BLUE + "GCE physics: "
                + String.format(Locale.ROOT, "%.3f", millis) + " ms");
        if (FiguraTailStressTest.isActive()) {
            int count = FiguraTailStressTest.activeCount();
            double stressMillis = FiguraTailStressTest.getLastUpdateMillis();
            event.getLeft().add(ChatFormatting.BLUE + "GCE stress(" + count + "): "
                    + String.format(Locale.ROOT, "%.3f", stressMillis) + " ms ("
                    + String.format(Locale.ROOT, "%.1f", stressMillis * 1000.0 / count)
                    + " us/tail)");
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) {
            return;
        }
        if (!mc.getDebugOverlay().showDebugScreen()) {
            return;
        }

        List<FiguraAvatar> layers = FiguraAvatarRegistry.getModel(mc.player)
                .getRenderLayers(mc.player);
        if (layers.isEmpty()) {
            return;
        }

        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        Matrix4fStack viewStack = RenderSystem.getModelViewStack();
        viewStack.pushMatrix();
        viewStack.mul(event.getModelViewMatrix());
        viewStack.translate(-(float) cam.x, -(float) cam.y, -(float) cam.z);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RenderType.LINES);
        for (FiguraAvatar layer : layers) {
            drawPhysics(layer.getPhysics(), consumer);
        }
        buffers.endBatch(RenderType.LINES);

        viewStack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
    }

    private static void drawPhysics(PhysBoneManager physics, VertexConsumer buffer) {
        for (PhysBone bone : physics.getBones()) {
            Vector3f base = bone.worldBase;
            Vector3f tip = bone.pos;
            if (bone.collided) {
                line(buffer, base, tip, 1f, 0.2f, 0.15f, 1f);
            } else {
                line(buffer, base, tip, 0.2f, 1f, 0.25f, 1f);
            }
            cross(buffer, tip, 0.035f, 1f, 1f, 1f, 1f);
        }

        for (PhysBoneCollider collider : physics.getColliders()) {
            boolean body = collider.id.startsWith("gce_");
            float r = body ? 0.1f : 1f;
            float g = body ? 0.9f : 0.15f;
            float b = body ? 1f : 1f;
            drawBox(buffer, collider.part, r, g, b, 0.9f);
        }
    }

    private static void drawBox(VertexConsumer buffer, FiguraModelPart part,
                                float r, float g, float b, float a) {
        Matrix4f world = part.worldMatrix;
        Vector3f from = part.cubeFrom;
        Vector3f to = part.cubeTo;
        Vector3f[] corners = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            float x = (i & 1) == 0 ? from.x : to.x;
            float y = (i & 2) == 0 ? from.y : to.y;
            float z = (i & 4) == 0 ? from.z : to.z;
            corners[i] = world.transformPosition(new Vector3f(x, y, z));
        }
        int[][] edges = {
                {0, 1}, {1, 3}, {3, 2}, {2, 0},
                {4, 5}, {5, 7}, {7, 6}, {6, 4},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] edge : edges) {
            line(buffer, corners[edge[0]], corners[edge[1]], r, g, b, a);
        }
    }

    private static void cross(VertexConsumer buffer, Vector3f p, float size,
                              float r, float g, float b, float a) {
        line(buffer, new Vector3f(p.x - size, p.y, p.z), new Vector3f(p.x + size, p.y, p.z), r, g, b, a);
        line(buffer, new Vector3f(p.x, p.y - size, p.z), new Vector3f(p.x, p.y + size, p.z), r, g, b, a);
        line(buffer, new Vector3f(p.x, p.y, p.z - size), new Vector3f(p.x, p.y, p.z + size), r, g, b, a);
    }

    private static void line(VertexConsumer buffer, Vector3f a, Vector3f b,
                             float r, float g, float bl, float alpha) {
        Vector3f normal = new Vector3f(b).sub(a);
        if (normal.lengthSquared() < 1.0e-8f) {
            normal.set(0f, 1f, 0f);
        } else {
            normal.normalize();
        }
        buffer.addVertex(a.x, a.y, a.z).setColor(r, g, bl, alpha)
                .setNormal(normal.x, normal.y, normal.z);
        buffer.addVertex(b.x, b.y, b.z).setColor(r, g, bl, alpha)
                .setNormal(normal.x, normal.y, normal.z);
    }
}
