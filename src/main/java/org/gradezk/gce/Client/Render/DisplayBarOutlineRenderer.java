package org.gradezk.gce.Client.Render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.gradezk.gce.Init.BlockEntities.DisplayBarBlockEntity;
import org.gradezk.gce.Init.Blocks.DisplayBarBlock;
import org.gradezk.gce.gcemod;
import org.joml.Matrix4f;
import org.joml.Matrix4fStack;

/**
 * Renders a soft golden glow around the item the player is looking at on a display bar, in the
 * style of the Glowing effect. It runs at the AFTER_LEVEL stage (after the whole world, before
 * the hand/UI) in two passes:
 * <ol>
 *   <li><b>Silhouette pass</b> - the item's sprite is drawn as a solid-white mask into an
 *       offscreen {@link RenderTarget} using the same world matrices as the normal item pass,
 *       so the mask covers exactly the item's screen silhouette.</li>
 *   <li><b>Glow pass</b> - a fullscreen quad samples the mask, blurs it and paints a golden
 *       halo (gce_item_glow shader) that hugs the clothing's shape and fades outwards. The
 *       shader discards the mask's interior, so the item itself is never tinted.</li>
 * </ol>
 * It only appears when the crosshair actually targets the bar, i.e. there is a clear line of
 * sight to it.
 */
@EventBusSubscriber(modid = gcemod.MODID, value = Dist.CLIENT)
public class DisplayBarOutlineRenderer {

    private static final int FULL_LIGHT = 0x00F000F0;

    /** Offscreen target that holds the item's white silhouette during pass 1. */
    private static RenderTarget silhouetteTarget;

    @SubscribeEvent
    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        // F1 hides the HUD; when the HUD is hidden the highlight must not be drawn either.
        if (mc.options.hideGui) {
            return;
        }
        Level level = mc.level;
        if (level == null) {
            return;
        }

        HitResult hit = mc.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos hitPos = blockHit.getBlockPos();
        BlockState hitState = level.getBlockState(hitPos);
        BlockPos upperPos;
        BlockState state;
        // The hanging items straddle both blocks, so the outline must also trigger when the
        // crosshair is on the LOWER half (the part of the clothes below the bar block).
        if (!(hitState.getBlock() instanceof DisplayBarBlock)) {
            return;
        }
        if (hitState.getValue(DisplayBarBlock.TOP)) {
            upperPos = hitPos;
            state = hitState;
        } else {
            upperPos = hitPos.above();
            state = level.getBlockState(upperPos);
            if (!(state.getBlock() instanceof DisplayBarBlock) || !state.getValue(DisplayBarBlock.TOP)) {
                return;
            }
        }
        if (!(level.getBlockEntity(upperPos.below()) instanceof DisplayBarBlockEntity be)) {
            return;
        }

        Direction facing = state.getValue(DisplayBarBlock.FACING);
        int slot = DisplayBarBlock.grabSlot(be, upperPos, facing, blockHit.getLocation(), event.getCamera().getPosition());
        if (slot < 0) {
            return;
        }
        ItemStack stack = be.getItem(slot);
        if (stack.isEmpty()) {
            return;
        }

        drawOutline(event, be, slot, facing, stack);
    }

    private static void drawOutline(RenderLevelStageEvent event, DisplayBarBlockEntity be,
                                    int slot, Direction facing, ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        ItemRenderer itemRenderer = mc.getItemRenderer();
        BakedModel model = itemRenderer.getModel(stack, be.getLevel(), null, slot + 1);

        RenderTarget mainTarget = mc.getMainRenderTarget();
        if (silhouetteTarget == null) {
            // Colour-only target: the mask does not need depth. The constructor resizes it, so
            // pass the current main-target size to avoid an all-zero first frame.
            silhouetteTarget = new TextureTarget(mainTarget.width, mainTarget.height, false, Minecraft.ON_OSX);
        }
        if (silhouetteTarget.width != mainTarget.width || silhouetteTarget.height != mainTarget.height) {
            silhouetteTarget.resize(mainTarget.width, mainTarget.height, Minecraft.ON_OSX);
        }
        silhouetteTarget.setClearColor(0.0F, 0.0F, 0.0F, 0.0F);
        silhouetteTarget.clear(false);

        Camera camera = event.getCamera();
        Vec3 cam = camera.getPosition();
        RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
        Matrix4fStack viewStack = RenderSystem.getModelViewStack();

        // -------- Pass 1: item silhouette into the offscreen mask target --------
        silhouetteTarget.bindWrite(true);
        viewStack.pushMatrix();
        viewStack.mul(event.getModelViewMatrix());
        viewStack.translate(-(float) cam.x, -(float) cam.y, -(float) cam.z);
        RenderSystem.applyModelViewMatrix();

        RenderType silhouette = ItemOutlineRenderType.silhouette();
        silhouette.setupRenderState();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.NEW_ENTITY);
        PoseStack pose = new PoseStack();
        BlockPos pos = be.getBlockPos();
        pose.translate(pos.getX(), pos.getY(), pos.getZ());
        // Mirror the item pass exactly: applyItemPose, then the HEAD camera transform (which
        // swaps in the head perspective model for neoforge:separate_transforms items), then
        // recentre the model to the block origin the same way ItemRenderer.render does.
        DisplayBarRenderer.applyItemPose(pose, facing, slot);
        model = model.applyTransform(ItemDisplayContext.HEAD, pose, false);
        pose.translate(-0.5f, -0.5f, -0.5f);
        itemRenderer.renderModelLists(model, stack, FULL_LIGHT, OverlayTexture.NO_OVERLAY, pose, buffer);
        BufferUploader.drawWithShader(buffer.buildOrThrow());
        silhouette.clearRenderState();

        viewStack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        silhouetteTarget.unbindWrite();

        // -------- Pass 2: blurred golden halo into the main target --------
        mainTarget.bindWrite(true);
        viewStack.pushMatrix();
        viewStack.identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.DISTANCE_TO_ORIGIN);

        RenderSystem.setShaderTexture(0, silhouetteTarget.getColorTextureId());
        RenderSystem.setShaderColor(1.0F, 0.85F, 0.35F, 1.0F);
        ItemOutlineRenderType.setGlowUniforms(silhouetteTarget.width, silhouetteTarget.height);

        RenderType glow = ItemOutlineRenderType.glow();
        glow.setupRenderState();
        BufferBuilder quad = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        quad.addVertex(-1.0F, -1.0F, 0.0F).setColor(255, 255, 255, 255);
        quad.addVertex(1.0F, -1.0F, 0.0F).setColor(255, 255, 255, 255);
        quad.addVertex(1.0F, 1.0F, 0.0F).setColor(255, 255, 255, 255);
        quad.addVertex(-1.0F, 1.0F, 0.0F).setColor(255, 255, 255, 255);
        BufferUploader.drawWithShader(quad.buildOrThrow());
        glow.clearRenderState();

        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        viewStack.popMatrix();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(event.getProjectionMatrix(), VertexSorting.DISTANCE_TO_ORIGIN);
    }
}