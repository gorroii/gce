package org.gradezk.gce.Init.Item;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;

public interface Cloth {
    GCEClothesSlot getClothingSlot();

    default boolean canDropOnDeath(Player player, ItemStack stack) {
        return true;
    }
}