package org.gradezk.gce.Init.Blocks;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.gradezk.gce.gcemod; // Import the Block class

public class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(gcemod.MODID);

    public static final DeferredHolder<Block, DisplayBarBlock> DISPLAY_BAR =
            BLOCKS.registerBlock("display_bar",
                    DisplayBarBlock::new, // <--- FIX: Use DisplayBarBlock, NOT DisplayBarBlockEntity
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.WOOD)
                            .strength(2.0F)
                            .noOcclusion());
}