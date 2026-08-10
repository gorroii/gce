package org.gradezk.gce.Init.BlockEntities;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.gradezk.gce.Init.Blocks.ModBlocks;
import org.gradezk.gce.gcemod;




public class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, gcemod.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DisplayBarBlockEntity>> DISPLAY_BAR =
            BLOCK_ENTITIES.register("display_bar", () ->
                    BlockEntityType.Builder.of(
                            // Use a lambda instead of a method reference to bypass Java compiler inference issues
                            (BlockPos pos, BlockState state) -> new DisplayBarBlockEntity(pos, state),
                            ModBlocks.DISPLAY_BAR.get()
                    ).build(null));
}