package org.gradezk.gce.Init.Blocks;

import org.gradezk.gce.Init.BlockEntities.DisplayBarBlockEntity;
import org.gradezk.gce.Init.Item.ClothItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A 2-block display bar (like a door): the LOWER block holds the 6-slot inventory,
 * the UPPER block holds the actual bar. The hanging items render from the bar down
 * into the LOWER block, so BOTH halves expose an invisible, forgiving click target
 * (UPPER_CLICK / LOWER_CLICK) and route interactions to the same bar handler. Splitting
 * the model into two normal blocks keeps every clickable surface inside its own block
 * bounds, so the bar stays interactable from any angle (a single block cannot have a
 * clickable shape protruding above y=1 - the interaction raycast never tests it).
 */
public class DisplayBarBlock extends Block implements EntityBlock {

    /** The bar surface, measured from the TOP of the LOWER block (i.e. inside the UPPER block). */
    public static final double BAR_UPPER_BOTTOM_Y = 10.0 / 16.0;   // 0.625 (absolute 1.625)
    public static final double BAR_UPPER_TOP_Y    = 12.0 / 16.0;   // 0.75  (absolute 1.75)
    /** Where rendered items sit, relative to the LOWER block. */
    public static final double BAR_ABS_TOP_Y      = 1.0 + BAR_UPPER_TOP_Y; // 1.75
    public static final int    SLOT_COUNT         = 6;

    /** Forgiving interaction band shared by both halves of the structure, so clicking a
     *  hanging item always lands on an interactive surface: from the lower block's clothes
     *  region up to the bar top. Y is relative to the UPPER block (lower block spans -1..0). */
    public static final double CLICK_Y_MIN = -1.0;          // bottom of the lower block region
    public static final double CLICK_Y_MAX = 12.0 / 16.0;   // 0.75 = bar top
    public static final double CLICK_Z_MIN = 3.0 / 16.0;    // 0.1875
    public static final double CLICK_Z_MAX = 13.0 / 16.0;   // 0.8125
    /** Thickness-centre of the bar and the hanging items; the plane slots are measured on. */
    public static final double BAR_Z_CENTER = (CLICK_Z_MIN + CLICK_Z_MAX) / 2.0; // 0.5

    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** True when a same-orientation bar sits on the left (model -X) side: hide the left beam. */
    public static final BooleanProperty LEFT = BooleanProperty.create("left");
    /** True when a same-orientation bar sits on the right (model +X) side: hide the right beam. */
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");

    // Bar geometry (pixel coords within the block, 0..16). These must match display_bar_lower.json
    // and display_bar_upper.json EXACTLY (helper = the foot at the bottom; leg = the vertical beam).
    // LEFT=true removes the whole x=0..1 side (helper+leg), RIGHT=true the whole x=15..16 side.
    private static final double[] L_TOP = {0, 10, 7, 16, 12, 9};   // upper: horizontal bar
    private static final double[] LOWER_LEFT_HELPER  = {0, 0, 1, 1, 2, 15};
    private static final double[] LOWER_LEFT_LEG     = {0, 2, 7, 1, 16, 9};
    private static final double[] LOWER_RIGHT_HELPER = {15, 0, 1, 16, 2, 15};
    private static final double[] LOWER_RIGHT_LEG    = {15, 2, 7, 16, 16, 9};
    private static final double[] UPPER_LEFT_LEG     = {0, 0, 7, 1, 10, 9};
    private static final double[] UPPER_RIGHT_LEG    = {15, 0, 7, 16, 10, 9};
    /** Invisible click target on the TOP block: covers the bar and the top of the hanging
     *  items (model x 0..16, y 0..12/16, z 3/16..13/16). Not part of collision/occlusion. */
    private static final double[] UPPER_CLICK        = {0, 0, 3, 16, 12, 13};
    /** Invisible click target on the BOTTOM block: covers the part of the hanging items that
     *  renders below y=1 (model y 4/16..16/16 = absolute 1.25..1.0+... inside the lower block).
     *  Only used for interaction; never for collision/occlusion. */
    private static final double[] LOWER_CLICK        = {0, 4, 3, 16, 16, 13};

    /** Rotates a model-space box (0..16) around the block center to match the blockstate y-rotation. */
    private static double[] rotateBox(double[] b, Direction facing) {
        double x1 = b[0], y1 = b[1], z1 = b[2], x2 = b[3], y2 = b[4], z2 = b[5];
        return switch (facing) {
            case EAST -> new double[]{16 - z2, y1, x1, 16 - z1, y2, x2};
            case SOUTH -> new double[]{16 - x2, y1, 16 - z2, 16 - x1, y2, 16 - z1};
            case WEST -> new double[]{z1, y1, 16 - x2, z2, y2, 16 - x1};
            default -> b; // NORTH
        };
    }

    private static VoxelShape addBox(VoxelShape shape, double[] b, Direction facing) {
        double[] r = rotateBox(b, facing);
        return Shapes.or(shape, Block.box(r[0], r[1], r[2], r[3], r[4], r[5]));
    }

    private static VoxelShape buildShape(boolean top, boolean left, boolean right, Direction facing) {
        VoxelShape shape = Shapes.empty();
        if (top) {
            shape = addBox(shape, L_TOP, facing);
            if (!left)  shape = addBox(shape, UPPER_LEFT_LEG, facing);
            if (!right) shape = addBox(shape, UPPER_RIGHT_LEG, facing);
        } else {
            if (!left) {
                shape = addBox(shape, LOWER_LEFT_HELPER, facing);
                shape = addBox(shape, LOWER_LEFT_LEG, facing);
            }
            if (!right) {
                shape = addBox(shape, LOWER_RIGHT_HELPER, facing);
                shape = addBox(shape, LOWER_RIGHT_LEG, facing);
            }
        }
        return shape;
    }

    public DisplayBarBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(TOP, false)
                .setValue(FACING, Direction.NORTH)
                .setValue(LEFT, false)
                .setValue(RIGHT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TOP, FACING, LEFT, RIGHT);
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = buildShape(state.getValue(TOP), state.getValue(LEFT), state.getValue(RIGHT), state.getValue(FACING));
        // Forgiving, invisible interaction targets matching where the hanging items render
        // (items hang from the bar down into the lower block), so clicking a visible item
        // always lands on an interactive surface, from either half of the structure.
        shape = addBox(shape, state.getValue(TOP) ? UPPER_CLICK : LOWER_CLICK, state.getValue(FACING));
        return shape;
    }

    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return buildShape(state.getValue(TOP), state.getValue(LEFT), state.getValue(RIGHT), state.getValue(FACING));
    }

    @Override
    public VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) {
        return buildShape(state.getValue(TOP), state.getValue(LEFT), state.getValue(RIGHT), state.getValue(FACING));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        if (state.getValue(TOP)) {
            return null; // only the lower half owns the inventory
        }
        return new DisplayBarBlockEntity(pos, state);
    }

    // ------------------------------------------------------------------
    // Placement / breaking of the 2-block structure
    // ------------------------------------------------------------------

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        BlockPos above = pos.above();
        if (pos.getY() < context.getLevel().getMaxBuildHeight() - 1
                && context.getLevel().getWorldBorder().isWithinBounds(above)
                && context.getLevel().getBlockState(above).canBeReplaced(context)) {
            BlockState state = this.defaultBlockState()
                    .setValue(FACING, context.getHorizontalDirection().getOpposite());
            return updateConnections(context.getLevel(), pos, state);
        }
        return null;
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), updateConnections(level, pos.above(), state.setValue(TOP, true)), 3);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(TOP)) {
            BlockState below = level.getBlockState(pos.below());
            return below.is(this) && !below.getValue(TOP);
        }
        return super.canSurvive(state, level, pos);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighborState,
                                     LevelAccessor level, BlockPos pos, BlockPos neighborPos) {
        if (!state.canSurvive(level, pos)) {
            return Blocks.AIR.defaultBlockState();
        }
        if (direction.getAxis().isHorizontal()) {
            return updateConnections(level, pos, state);
        }
        return state;
    }

    // ------------------------------------------------------------------
    // Connection-based beam culling: a same-orientation bar to the model's
    // right (+X) hides the right beam, one to the left (-X) hides the left
    // beam. The returned state from updateShape is applied by the vanilla
    // neighbor updater, so recomputing here keeps both halves in sync.
    // ------------------------------------------------------------------

    private static BlockState updateConnections(LevelAccessor level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        boolean right = isSameBar(level, pos, state, facing.getClockWise());
        boolean left = isSameBar(level, pos, state, facing.getCounterClockWise());
        return state.setValue(RIGHT, right).setValue(LEFT, left);
    }

    private static boolean isSameBar(LevelAccessor level, BlockPos pos, BlockState state, Direction dir) {
        BlockState neighbor = level.getBlockState(pos.relative(dir));
        return neighbor.is(state.getBlock())
                && neighbor.getValue(FACING) == state.getValue(FACING)
                && neighbor.getValue(TOP) == state.getValue(TOP);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock())) {
            if (state.getValue(TOP)) {
                // Breaking the upper half: silently remove the lower half (its onRemove drops the contents).
                BlockPos below = pos.below();
                BlockState belowState = level.getBlockState(below);
                if (belowState.is(this) && !belowState.getValue(TOP)) {
                    level.setBlock(below, Blocks.AIR.defaultBlockState(), 35);
                    level.levelEvent(2001, below, Block.getId(belowState));
                }
            } else {
                // Breaking the lower half: drop the displayed items, then remove the upper half.
                if (level.getBlockEntity(pos) instanceof DisplayBarBlockEntity be) {
                    be.dropContents(level, pos);
                }
                BlockPos above = pos.above();
                BlockState aboveState = level.getBlockState(above);
                if (aboveState.is(this) && aboveState.getValue(TOP)) {
                    level.setBlock(above, Blocks.AIR.defaultBlockState(), 35);
                    level.levelEvent(2001, above, Block.getId(aboveState));
                }
            }
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }

    // ------------------------------------------------------------------
    // Interaction: the bar lives in the UPPER block, the inventory lives in the LOWER block.
    // ------------------------------------------------------------------

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level,
                                              BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        DisplayBarContext ctx = findBarContext(level, pos, state);
        if (ctx == null) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        return handleBarClick(stack, level, ctx.lowerPos(), ctx.upperState(), player, hit, ctx.blockEntity());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        // useWithoutItem is also reached after useItemOn passes for a NON-empty hand (e.g. a
        // non-cloth item) - only retrieve when the player is actually clicking with an empty hand.
        if (!player.getMainHandItem().isEmpty()) {
            return InteractionResult.PASS;
        }
        DisplayBarContext ctx = findBarContext(level, pos, state);
        if (ctx == null) {
            return InteractionResult.PASS;
        }
        ItemInteractionResult result = handleBarClick(ItemStack.EMPTY, level, ctx.lowerPos(), ctx.upperState(), player, hit, ctx.blockEntity());
        return result == ItemInteractionResult.SUCCESS ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    /**
     * Both halves of the structure are clickable (the hanging items straddle the two
     * blocks), so resolve to the canonical bar state regardless of which half was hit.
     */
    private static DisplayBarContext findBarContext(Level level, BlockPos pos, BlockState state) {
        BlockPos upperPos = state.getValue(TOP) ? pos : pos.above();
        BlockState upperState = upperPos == pos ? state : level.getBlockState(upperPos);
        if (!(upperState.getBlock() instanceof DisplayBarBlock) || !upperState.getValue(TOP)) {
            return null;
        }
        BlockPos lowerPos = upperPos.below();
        BlockState lowerState = level.getBlockState(lowerPos);
        if (!(lowerState.getBlock() instanceof DisplayBarBlock) || lowerState.getValue(TOP)) {
            return null;
        }
        if (!(level.getBlockEntity(lowerPos) instanceof DisplayBarBlockEntity be)) {
            return null;
        }
        return new DisplayBarContext(lowerPos, upperState, be);
    }

    private record DisplayBarContext(BlockPos lowerPos, BlockState upperState, DisplayBarBlockEntity blockEntity) {}

    /** Converts a world offset (relative to the block's min corner, 0..1) into a model
     *  coordinate (0..1) along the given axis. The blockstate rotates the model by y
     *  (facing), so when the axis points west/north the coordinate is measured from the
     *  far edge and must be flipped: model = 1 - offset. */
    private static double axisCoord(double dx, double dz, Direction axis) {
        int sx = axis.getStepX();
        int sz = axis.getStepZ();
        if (sx != 0) {
            return sx > 0 ? dx : 1.0 - dx;
        }
        return sz > 0 ? dz : 1.0 - dz;
    }

    /**
     * Projects a world-space hit location onto the bar's slot axis and returns which
     * display slot it lands in, or -1 when the hit is outside the interactive region.
     * Shared by click handling and the client renderer so the highlighted item is
     * exactly the one the player can click.
     */
    public static int slotAtHit(BlockPos upperPos, Direction facing, Vec3 hit, Vec3 eye) {
        Direction barAxis = facing.getClockWise();     // model +X (slot direction)
        Direction barThickness = facing.getOpposite(); // model +Z (bar is 7/16..9/16 wide)

        double dx = hit.x - upperPos.getX();
        double dy = hit.y - upperPos.getY();
        double dz = hit.z - upperPos.getZ();

        // Accept anywhere over the bar AND the hanging items (forgiving click target, matching UPPER_CLICK).
        double localY = dy;
        double localZ = axisCoord(dx, dz, barThickness);
        double epsilon = 0.0625;
        if (localY < CLICK_Y_MIN - epsilon || localY > CLICK_Y_MAX + epsilon
                || localZ < CLICK_Z_MIN - epsilon || localZ > CLICK_Z_MAX + epsilon) {
            return -1;
        }

        double localX = Mth.clamp(aimLocalX(barAxis, barThickness, upperPos, hit, eye), 0.0, 0.9999);
        return Mth.clamp((int) (localX * SLOT_COUNT), 0, SLOT_COUNT - 1);
    }

    /**
     * The pick point returned by the raycast lies on the OUTER face of the forgiving
     * click box (up to 5/16 of a block in front of/behind the bar), so at typical
     * interact distance its horizontal coordinate is offset from the item the player is
     * actually aiming at - the closer and more off-axis the view, the larger the slot
     * bias. This projects the hit along the aim ray onto the bar's thickness-centre
     * plane (the plane running through the bar and the hanging items), recovering the
     * true aimed coordinate. For rays parallel to that plane it falls back to the raw
     * surface coordinate.
     */
    private static double aimLocalX(Direction barAxis, Direction barThickness, BlockPos upperPos,
                                    Vec3 hit, Vec3 eye) {
        double dx = hit.x - upperPos.getX();
        double dz = hit.z - upperPos.getZ();
        double uHit = axisCoord(dx, dz, barThickness);
        Vec3 dir = hit.subtract(eye).normalize();
        int sx = barThickness.getStepX();
        int sz = barThickness.getStepZ();
        double du = sx != 0 ? dir.x * sx : dir.z * sz;
        if (Math.abs(du) < 1.0E-4) {
            return axisCoord(dx, dz, barAxis);
        }
        // Distance in blocks from the surface hit to the thickness-centre plane along the ray.
        double extra = (BAR_Z_CENTER - uHit) / du;
        if (!(extra > -4.0 && extra < 4.0)) {
            // Grazing ray that meets the plane far away: not meaningfully aimed at the bar.
            return axisCoord(dx, dz, barAxis);
        }
        double t = hit.distanceTo(eye) + extra;
        if (!(t > 0.0)) {
            return axisCoord(dx, dz, barAxis);
        }
        Vec3 aim = eye.add(dir.scale(t));
        return axisCoord(aim.x - upperPos.getX(), aim.z - upperPos.getZ(), barAxis);
    }

    /**
     * The slot an empty-hand grab should target: the aimed-at slot when it holds an item,
     * otherwise the filled slot nearest the aim point along the bar. This lets players grab
     * items through the bar hitbox even when the crosshair lands on an empty slot or when
     * looking at the bar sideways. Returns -1 when the aim region has no items at all.
     */
    public static int grabSlot(DisplayBarBlockEntity be, BlockPos upperPos, Direction facing, Vec3 hit, Vec3 eye) {
        int aimed = slotAtHit(upperPos, facing, hit, eye);
        if (aimed < 0) {
            return -1;
        }
        if (!be.getItem(aimed).isEmpty()) {
            return aimed;
        }
        Direction barAxis = facing.getClockWise(); // model +X (slot direction)
        double localX = aimLocalX(barAxis, facing.getOpposite(), upperPos, hit, eye);
        int best = -1;
        double bestDist = Double.MAX_VALUE;
        for (int i = 0; i < SLOT_COUNT; i++) {
            if (be.getItem(i).isEmpty()) {
                continue;
            }
            double center = (i + 0.5) / SLOT_COUNT;
            double dist = Math.abs(localX - center);
            if (dist < bestDist) {
                bestDist = dist;
                best = i;
            }
        }
        return best;
    }

    /**
     * Hit coordinates are relative to the UPPER block (the block that was clicked).
     * They are projected onto the model axes (which rotate with FACING): the bar's
     * length runs along model +X = facing.getClockWise(), its thickness along
     * model +Z = facing.getOpposite(). X position on the bar maps to slot 0..5.
     */
    private ItemInteractionResult handleBarClick(ItemStack stack, Level level, BlockPos lowerPos,
                                                 BlockState upperState, Player player,
                                                 BlockHitResult hit, DisplayBarBlockEntity be) {
        BlockPos upperPos = lowerPos.above();
        Direction facing = upperState.getValue(FACING);

        int slot = slotAtHit(upperPos, facing, hit.getLocation(), player.getEyePosition());
        if (slot < 0) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        // Only cloth items may be displayed.
        if (!stack.isEmpty() && !(stack.getItem() instanceof ClothItem)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }

        if (level.isClientSide()) {
            return ItemInteractionResult.SUCCESS;
        }

        // Empty hand: prioritise grabbing a filled slot, even when the aim is on an empty
        // slot or the bar is being looked at sideways.
        if (stack.isEmpty()) {
            slot = grabSlot(be, upperPos, facing, hit.getLocation(), player.getEyePosition());
            if (slot < 0) {
                return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            }
        }

        ItemStack current = be.getItem(slot);

        if (!stack.isEmpty()) {
            be.setItem(slot, stack.copyWithCount(1));
            if (!current.isEmpty()
                    && !ItemStack.isSameItemSameComponents(stack, current)
                    && !player.getInventory().add(current)) {
                player.drop(current, false);
            }
            if (!player.isCreative()) {
                stack.shrink(1);
            }
        } else {
            if (!current.isEmpty()) {
                be.setItem(slot, ItemStack.EMPTY);
                if (!player.getInventory().add(current)) {
                    player.drop(current, false);
                }
            }
        }

        be.setChanged();
        return ItemInteractionResult.SUCCESS;
    }
}
