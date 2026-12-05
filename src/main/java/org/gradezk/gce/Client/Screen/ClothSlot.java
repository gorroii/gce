package org.gradezk.gce.Client.Screen;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;
import org.gradezk.gce.Init.Item.Cloth;
import org.gradezk.gce.Network.ServerSync;

public class ClothSlot extends SlotItemHandler {

    private final Player player;
    private final GCEClothesSlot slot;

    public ClothSlot(ClothingItemHandler handler, int index, int x, int y, Player player) {
        super(handler, index, x, y);
        this.player = player;
        this.slot = GCEClothesSlot.getFromID(index);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return stack.getItem() instanceof Cloth cloth
                && cloth.getClothingSlot() == slot;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (player instanceof ServerPlayer serverPlayer) {
            var clothingData = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());
            ServerSync.clothingToAll(serverPlayer, clothingData);
            ServerSync.rebuildSkinForAll(serverPlayer);
        }
    }
}