package org.gradezk.gce.Client.Render;


import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;

import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import org.gradezk.gce.Init.BlockEntities.DisplayBarBlockEntity;
import org.gradezk.gce.Init.Blocks.DisplayBarBlock;


public class DisplayBarRenderer implements BlockEntityRenderer<DisplayBarBlockEntity> {

    /** Item center height: hangs below the bar (bar bottom is 1.625). */
    static final float HANG_Y     = 1.1f;
    static final int   SLOTS      = DisplayBarBlock.SLOT_COUNT;      // 6
    static final float SLOT_W     = 1.0f / SLOTS;
    /** Size of the rendered clothes on the bar. */
    static final float ITEM_SCALE = 1f;

    public DisplayBarRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public AABB getRenderBoundingBox(DisplayBarBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).expandTowards(0.0, 2.0, 0.0).inflate(1.0);
    }

    /** Blockstate y-rotation for each facing (north=0, east=90, south=180, west=270). */
    static float yawFor(Direction facing) {
        return switch (facing) {
            case EAST -> 90.0f;
            case SOUTH -> 180.0f;
            case WEST -> 270.0f;
            default -> 0.0f;
        };
    }

    /** Applies the local (block-origin) transform for the item hanging in a slot. Shared
     *  by the item pass and the outline renderer so the halo always hugs the clothes. */
    static void applyItemPose(PoseStack pose, Direction facing, int slot) {
        float x = (slot + 0.5f) * SLOT_W;
        pose.translate(0.5f, HANG_Y, 0.5f);
        pose.mulPose(Axis.YP.rotationDegrees(-yawFor(facing)));
        pose.translate(x - 0.5f, 0.0f, 0.0f);
        pose.mulPose(Axis.YP.rotationDegrees(90.0f));
        pose.scale(ITEM_SCALE, ITEM_SCALE, ITEM_SCALE);
    }

    @Override
    public void render(DisplayBarBlockEntity be, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight, int packedOverlay) {
        ItemRenderer itemRenderer = Minecraft.getInstance().getItemRenderer();
        Direction facing = be.getBlockState().getValue(DisplayBarBlock.FACING);

        for (int i = 0; i < SLOTS; i++) {
            ItemStack stack = be.getItem(i);
            if (stack.isEmpty()) continue;

            pose.pushPose();
            // The item model is a flat quad facing +Z (south); rotate +90deg around Y so
            // it faces the model +X and stands perpendicular to the bar (which runs along X).
            applyItemPose(pose, facing, i);
            // NONE = identity camera transform, so we fully control position/orientation here.
            itemRenderer.renderStatic(stack, ItemDisplayContext.NONE,
                    packedLight, packedOverlay, pose, buffer, be.getLevel(), i + 1);
            pose.popPose();
        }
    }
}
