package org.gradezk.gce.figura.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.gradezk.gce.figura.parsers.FiguraAvatar;
import org.gradezk.gce.figura.physics.PhysBone;
import org.gradezk.gce.figura.physics.PhysBoneCollider;
import org.gradezk.gce.figura.physics.PhysBoneManager;
import org.gradezk.gce.gcemod;
import org.joml.Matrix4f;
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

    /** Must match {@code PhysBoneManager.WORLD_SCALE}. */
    private static final float WORLD_SCALE = 1.0666666667f;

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
        event.getLeft().add(ChatFormatting.BLUE + "GCE world: "
                + org.gradezk.gce.figura.physics.WorldCollisionCache.scannedBlocksThisTick()
                + " blocks/tick, "
                + org.gradezk.gce.figura.physics.WorldCollisionCache.regionsThisTick()
                + " scans, "
                + (org.gradezk.gce.figura.physics.WorldCollisionCache.isSharing()
                ? "shared" : "per-avatar"));
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        // Draw during the entity stage so the overlay uses the exact same pose
        // stack and camera-relative space as the avatar models. Doing this at
        // AFTER_LEVEL via the RenderSystem model-view stack made the boxes drift
        // from the model whenever the camera/player rotated.
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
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

        Vec3 cam = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f matrix = pose.last().pose();

        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer consumer = buffers.getBuffer(RenderType.LINES);
        for (FiguraAvatar layer : layers) {
            drawPhysics(layer.getPhysics(), consumer, matrix);
        }
        pose.popPose();
        buffers.endBatch(RenderType.LINES);
    }

    private static void drawPhysics(PhysBoneManager physics, VertexConsumer buffer, Matrix4f matrix) {
        for (PhysBone bone : physics.getBones()) {
            Vector3f base = bone.worldBase;
            Vector3f tip = bone.pos;
            if (bone.collided) {
                line(buffer, matrix, base, tip, 1f, 0.2f, 0.15f, 1f);
            } else {
                line(buffer, matrix, base, tip, 0.2f, 1f, 0.25f, 1f);
            }
            cross(buffer, matrix, tip, 0.035f, 1f, 1f, 1f, 1f);
        }

        for (PhysBoneCollider collider : physics.getColliders()) {
            boolean body = collider.id.startsWith("gce_");
            float r = body ? 0.1f : 1f;
            float g = body ? 0.9f : 0.15f;
            float b = body ? 1f : 1f;
            drawCollider(buffer, matrix, collider, r, g, b, 0.9f);
        }
    }

    /**
     * Draws the exact collision box the solver used this frame.
     *
     * <p>Do not draw {@code part.worldMatrix * cubeFrom/cubeTo}: collider faces
     * are built before the part matrices are refreshed, so the rendered part and
     * the collision volume differ by one frame. Drawing the {@code FACE_S} data
     * (corner, unit axes, model-unit sizes) is the same geometry the node test
     * reads, including the solver's {@code 16 * WORLD_SCALE} conversion.</p>
     */
    private static void drawCollider(VertexConsumer buffer, Matrix4f matrix,
                                     PhysBoneCollider collider,
                                     float r, float g, float b, float a) {
        int face = PhysBoneCollider.FACE_S;
        Vector3f origin = collider.facePos[face];
        Vector3f[] axes = collider.faceNormals[face];
        Vector3f size = collider.faceSize[face];

        // The solver divides face sizes by 16 * WORLD_SCALE to get blocks.
        float unit = 16f * WORLD_SCALE;
        Vector3f ax = new Vector3f(axes[0]).mul(size.x / unit);
        Vector3f ay = new Vector3f(axes[1]).mul(size.y / unit);
        Vector3f az = new Vector3f(axes[2]).mul(size.z / unit);

        Vector3f[] corners = new Vector3f[8];
        for (int i = 0; i < 8; i++) {
            Vector3f corner = new Vector3f(origin);
            if ((i & 1) != 0) {
                corner.sub(ax);
            }
            if ((i & 2) != 0) {
                corner.sub(ay);
            }
            if ((i & 4) != 0) {
                corner.sub(az);
            }
            corners[i] = corner;
        }
        int[][] edges = {
                {0, 1}, {1, 3}, {3, 2}, {2, 0},
                {4, 5}, {5, 7}, {7, 6}, {6, 4},
                {0, 4}, {1, 5}, {2, 6}, {3, 7}
        };
        for (int[] edge : edges) {
            line(buffer, matrix, corners[edge[0]], corners[edge[1]], r, g, b, a);
        }
    }

    private static void cross(VertexConsumer buffer, Matrix4f matrix, Vector3f p, float size,
                              float r, float g, float b, float a) {
        line(buffer, matrix, new Vector3f(p.x - size, p.y, p.z),
                new Vector3f(p.x + size, p.y, p.z), r, g, b, a);
        line(buffer, matrix, new Vector3f(p.x, p.y - size, p.z),
                new Vector3f(p.x, p.y + size, p.z), r, g, b, a);
        line(buffer, matrix, new Vector3f(p.x, p.y, p.z - size),
                new Vector3f(p.x, p.y, p.z + size), r, g, b, a);
    }

    private static void line(VertexConsumer buffer, Matrix4f matrix, Vector3f a, Vector3f b,
                             float r, float g, float bl, float alpha) {
        Vector3f normal = new Vector3f(b).sub(a);
        if (normal.lengthSquared() < 1.0e-8f) {
            normal.set(0f, 1f, 0f);
        } else {
            normal.normalize();
        }
        buffer.addVertex(matrix, a.x, a.y, a.z).setColor(r, g, bl, alpha)
                .setNormal(normal.x, normal.y, normal.z);
        buffer.addVertex(matrix, b.x, b.y, b.z).setColor(r, g, bl, alpha)
                .setNormal(normal.x, normal.y, normal.z);
    }
}
