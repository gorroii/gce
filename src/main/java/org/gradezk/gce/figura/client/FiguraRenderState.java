package org.gradezk.gce.figura.client;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.gradezk.gce.gcemod;

/**
 * Tracks whether the current draw is the in-world level pass.
 *
 * <p>{@code LivingEntityRenderer.render} is also used for the player preview in
 * GUIs (inventory, editor, ...). Those poses are not world-space, so physics
 * must not treat them as the avatar's world transform. {@code RenderLevelStageEvent}
 * brackets the level pass: it starts before entities and ends before the GUI.</p>
 */
@EventBusSubscriber(modid = gcemod.MODID, value = Dist.CLIENT)
public final class FiguraRenderState {

    private static boolean renderingLevel;
    private static long frame;

    private FiguraRenderState() {
    }

    /** True between {@code AFTER_SKY} and {@code AFTER_LEVEL} of the current frame. */
    public static boolean isRenderingLevel() {
        return renderingLevel;
    }

    /**
     * Monotonic id of the frame being rendered. Physics must advance at most
     * once per frame no matter how many times the same avatar is drawn (world
     * pass + inventory/editor previews), so callers compare this value.
     */
    public static long frame() {
        return frame;
    }

    @SubscribeEvent
    public static void onFrame(RenderFrameEvent.Pre event) {
        frame++;
    }

    @SubscribeEvent
    public static void onRenderStage(RenderLevelStageEvent event) {
        RenderLevelStageEvent.Stage stage = event.getStage();
        if (stage == RenderLevelStageEvent.Stage.AFTER_SKY) {
            renderingLevel = true;
            // Give any in-progress world-snapshot rebuild a fresh block budget
            // for this frame before entity physics runs.
            org.gradezk.gce.figura.physics.WorldCollisionCache.beginFrame();
        } else if (stage == RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            renderingLevel = false;
        }
    }
}
