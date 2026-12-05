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

    /** Bar underside in the LOWER block's frame (bar sits in the upper block: upper-bottom 10/16
     *  is absolute 1.625). Garments hang so their TOP edge sits just below the rod. */
    static final float BAR_BOTTOM_Y = (float) (DisplayBarBlock.BAR_UPPER_BOTTOM_Y + 1.0);   // 1.625
    static final int   SLOTS       = DisplayBarBlock.SLOT_COUNT;      // 6
    static final float SLOT_W      = 1.0f / SLOTS;
    /** Garment size matches the slot width (1/6 block) so adjacent items don't overlap. */
    static final float ITEM_SCALE  = 1f;
    /** Garment centre so its TOP edge (visible edge of the sprite) is the rod underside:
     *  top = HANG_Y + ITEM_SCALE/2 = 1.6, rod bottom = 1.625. */
    static final float HANG_Y = BAR_BOTTOM_Y - ITEM_SCALE * 0.5f - 0.025f;

    public DisplayBarRenderer(BlockEntityRendererProvider.Context ctx) {}

    @Override
    public AABB getRenderBoundingBox(DisplayBarBlockEntity blockEntity) {
        return new AABB(blockEntity.getBlockPos()).expandTowards(0.0, 2.0, 0.0).inflate(1.0);
    }

    /**
     * Yaw used as rotY(-yaw) in applyItemPose to ORIENT the garment (which way its flat
     * face and width point). It never affects the slot position - that comes from
     * facing.getClockWise() so it always matches slotAtHit().
     * The blockstate maps the model so that model +X goes: NORTH->+X, EAST>-Z, SOUTH>-X,
     * WEST->+Z; rotating the garment 90deg on top gives each facing a face with its flat
     * side perpendicular to the bar, hanging face-out towards the bar's open side.
     */
    static float yawFor(Direction facing) {
        return switch (facing) {
            case EAST -> -90.0f;
            case SOUTH -> 180.0f;
            case WEST -> 90.0f;
            default -> 0.0f;
        };
    }

    /** Applies the local (block-origin) transform for the garment hanging in a slot. Shared
     *  by the item pass and the outline renderer so the halo always hugs the clothes.
     *  The slot's CENTRE is placed by the same mapping slotAtHit() uses for clicking (the
     *  bar's model +X axis = facing.getClockWise()), so draw, click and glow can never
     *  disagree; yawFor only orients the garment, it never moves its centre. */
    static void applyItemPose(PoseStack pose, Direction facing, int slot) {
        Direction barAxis = facing.getClockWise();      // model +X = slot direction (matches click)
        float x = (slot + 0.5f) * SLOT_W;               // slot centre on the model axis
        float off = x - 0.5f;
        float cx = 0.5f + barAxis.getStepX() * off;     // block-space centre
        float cz = 0.5f + barAxis.getStepZ() * off;
        pose.translate(cx, HANG_Y, cz);
        pose.mulPose(Axis.YP.rotationDegrees(-yawFor(facing)));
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
            applyItemPose(pose, facing, i);
            // HEAD: renderStatic applies the item's display.head transform and, for
            // neoforge:separate_transforms items, swaps in the head perspective model
            // (white_shirt → white_shirt_bar, the hang-on-bar sprite). The outline
            // renderer mirrors this chain via BakedModel.applyTransform so the glow
            // hugs the exact same rendered geometry.
            itemRenderer.renderStatic(stack, ItemDisplayContext.HEAD,
                    packedLight, packedOverlay, pose, buffer, be.getLevel(), i + 1);
            pose.popPose();
        }
    }
}