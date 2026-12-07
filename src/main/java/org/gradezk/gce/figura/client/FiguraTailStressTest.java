package org.gradezk.gce.figura.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.gradezk.gce.figura.model.VanillaModelData;
import org.gradezk.gce.figura.parsers.FiguraAvatar;
import org.gradezk.gce.figura.parsers.FiguraModelLoader;
import org.gradezk.gce.gcemod;
import org.joml.Matrix4f;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * Client-side stress test: renders N independently simulated copies of the
 * stress-test tail as spinning actors around the player.
 *
 * <p>This is deliberately not a real entity. Nothing is sent to the server and
 * no chunks are modified; each instance owns a {@link FiguraAvatar} with its own
 * {@code PhysBoneManager} and native solver state. {@link #stop()} closes those
 * solvers and drops every reference so the next GC frees the avatars/textures
 * references (textures themselves stay in the mod's shared cache).</p>
 */
@EventBusSubscriber(modid = gcemod.MODID, value = Dist.CLIENT)
public final class FiguraTailStressTest {

    private static final Logger LOGGER = LoggerFactory.getLogger("gce-figura-stress");
    private static final VanillaModelData EMPTY_VANILLA = new VanillaModelData();

    private static final List<Instance> INSTANCES = new ArrayList<>();
    private static long endNanos;
    private static double lastUpdateMillis;
    private static int lastRequested;

    private FiguraTailStressTest() {
    }

    /**
     * Starts a run, replacing any previous one.
     *
     * @return the number of tails that were actually created
     */
    public static int start(int seconds, int count, double originX, double originY, double originZ) {
        stop();
        lastRequested = count;

        List<FiguraAvatar> avatars = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            try {
                avatars.add(FiguraModelLoader.loadResource(FiguraBuiltinModels.STRESS_TAIL_MODEL));
            } catch (Exception e) {
                LOGGER.warn("Stress test could not load tail #{}: {}", i, e.toString());
                break;
            }
        }
        if (avatars.isEmpty()) {
            return 0;
        }

        int columns = (int) Math.ceil(Math.sqrt(avatars.size()));
        int rows = (int) Math.ceil(avatars.size() / (double) columns);
        double spacing = 1.35;
        for (int i = 0; i < avatars.size(); i++) {
            int column = i % columns;
            int row = i / columns;
            double x = originX + (column - (columns - 1) / 2.0) * spacing;
            double z = originZ + (row - (rows - 1) / 2.0) * spacing;
            double y = originY + (i % 4) * 0.4;
            float phase = (i * 47.0f) % 360.0f;
            float spinPerTick = 0.8f + (i % 7) * 0.18f;
            INSTANCES.add(new Instance(avatars.get(i), x, y, z, phase, spinPerTick));
        }

        endNanos = System.nanoTime() + seconds * 1_000_000_000L;
        lastUpdateMillis = 0.0;
        LOGGER.info("Stress test started: {} tails for {} s", INSTANCES.size(), seconds);
        return INSTANCES.size();
    }

    /** Removes every stress tail and releases its native solver state. */
    public static void stop() {
        for (Instance instance : INSTANCES) {
            try {
                instance.avatar.getPhysics().close();
            } catch (Throwable ignored) {
                // Cleanup must never fail the client tick.
            }
        }
        INSTANCES.clear();
        endNanos = 0L;
        lastUpdateMillis = 0.0;
    }

    public static boolean isActive() {
        return !INSTANCES.isEmpty();
    }

    public static int activeCount() {
        return INSTANCES.size();
    }

    public static int lastRequested() {
        return lastRequested;
    }

    public static double getLastUpdateMillis() {
        return lastUpdateMillis;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (!INSTANCES.isEmpty() && System.nanoTime() >= endNanos) {
            int count = INSTANCES.size();
            stop();
            LOGGER.info("Stress test finished: removed {} tails", count);
        }
    }

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || INSTANCES.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) {
            return;
        }

        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double timeTicks = mc.level.getGameTime() + partialTick;

        // Physics first: time only the update work, not the draw calls.
        // Reuse one matrix so the benchmark does not measure its own allocations.
        Matrix4f avatarToWorld = new Matrix4f();
        long start = System.nanoTime();
        for (Instance instance : INSTANCES) {
            float yaw = Mth.wrapDegrees(instance.phase + (float) timeTicks * instance.spinPerTick);
            // Same chain as the render pass below, so simulated and drawn
            // tails use one transform instead of two hand-matched copies.
            avatarToWorld.identity()
                    .translate((float) instance.x, (float) instance.y, (float) instance.z)
                    .rotateY((float) Math.toRadians(180.0 - yaw))
                    .scale(-1f, -1f, 1f)
                    .scale(0.9375f)
                    .translate(0f, -1.501f, 0f)
                    .translate(0f, 1.5f, 0f)
                    .rotateZ((float) Math.PI)
                    .scale(1f / 16f);
            instance.avatar.update(timeTicks, EMPTY_VANILLA, avatarToWorld);
        }
        lastUpdateMillis = (System.nanoTime() - start) / 1_000_000.0;

        Vec3 camera = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Instance instance : INSTANCES) {
            float yaw = Mth.wrapDegrees(instance.phase + (float) timeTicks * instance.spinPerTick);
            pose.pushPose();
            pose.translate(instance.x - camera.x, instance.y - camera.y, instance.z - camera.z);
            pose.mulPose(Axis.YP.rotationDegrees(180.0f - yaw));
            // Match the vanilla living-entity transform so FiguraAvatar.render's
            // own compensation lands the model in the same space as a player.
            pose.scale(-1f, -1f, 1f);
            pose.scale(0.9375f, 0.9375f, 0.9375f);
            pose.translate(0f, -1.501f, 0f);
            instance.avatar.render(pose, buffers, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, 1.0f, EMPTY_VANILLA);
            pose.popPose();
        }
        buffers.endBatch();
    }

    private static final class Instance {
        final FiguraAvatar avatar;
        final double x;
        final double y;
        final double z;
        final float phase;
        final float spinPerTick;

        Instance(FiguraAvatar avatar, double x, double y, double z, float phase, float spinPerTick) {
            this.avatar = avatar;
            this.x = x;
            this.y = y;
            this.z = z;
            this.phase = phase;
            this.spinPerTick = spinPerTick;
        }
    }
}
