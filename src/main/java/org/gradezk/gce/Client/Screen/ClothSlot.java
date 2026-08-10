package org.gradezk.gce.Client.Screen;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.SlotItemHandler;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;
import org.gradezk.gce.Init.Item.Cloth;
import org.gradezk.gce.Network.Packets.RebuildSkinPacket;
import org.gradezk.gce.Network.Packets.SyncClothingPacket;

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
        if (!player.level().isClientSide()) {

            var clothingData = player.getData(org.gradezk.gce.AttachmentData.ClothesDataComponents.PLAYER_CLOTHING.get());
            PacketDistributor.sendToAllPlayers(new SyncClothingPacket(player.getUUID(),clothingData));
            PacketDistributor.sendToAllPlayers(new RebuildSkinPacket(player.getUUID()));
            // TODO: sync packets
            // ClothesPacketUtils.sendClothesToAll(player);
        }
    }
}