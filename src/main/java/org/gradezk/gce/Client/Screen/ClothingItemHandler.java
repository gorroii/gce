package org.gradezk.gce.Client.Screen;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
import org.gradezk.gce.Init.Item.Cloth;
import org.gradezk.gce.Network.Packets.RebuildSkinPacket;
import org.gradezk.gce.Network.Packets.SyncClothingPacket;
import org.jetbrains.annotations.NotNull;

public class ClothingItemHandler implements IItemHandlerModifiable {

    private final Player player;
    private final GCEClothesSlot[] slots = GCEClothesSlot.values();

    public ClothingItemHandler(Player player) {
        this.player = player;
    }

    @Override
    public int getSlots() {
        return slots.length;
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        if (slot < 0 || slot >= slots.length) return ItemStack.EMPTY;
        return getData().getSlot(slots[slot]);
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        if (slot < 0 || slot >= slots.length) return stack;
        if (stack.isEmpty()) return ItemStack.EMPTY;

        // Check if item fits this slot
        if (!(stack.getItem() instanceof Cloth cloth)) return stack;
        if (cloth.getClothingSlot() != slots[slot]) return stack;

        // Check if slot is already occupied
        if (!getStackInSlot(slot).isEmpty()) return stack;

        if (!simulate) {
            PlayerClothingData newData = getData().withSlot(slots[slot], stack.copyWithCount(1));
            setData(newData);

            // Send updates after data changes
            sendUpdates();
        }

        ItemStack remaining = stack.copy();
        remaining.shrink(1);
        return remaining;
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (slot < 0 || slot >= slots.length) return ItemStack.EMPTY;

        ItemStack existing = getStackInSlot(slot);
        if (existing.isEmpty()) return ItemStack.EMPTY;

        ItemStack extracted = existing.copyWithCount(Math.min(amount, existing.getCount()));

        if (!simulate) {
            setData(getData().withSlot(slots[slot], ItemStack.EMPTY));

            // Send updates after data changes
            sendUpdates();
        }

        return extracted;
    }

    // Add this helper method
    private void sendUpdates() {
        if (!player.level().isClientSide()) {
            // Get the updated clothing data
            PlayerClothingData clothingData = getData();

            // Send sync packet to all players (to update their view of this player)
            PacketDistributor.sendToAllPlayers(new SyncClothingPacket(player.getUUID(),clothingData));

            // Send rebuild skin packet to clear cache and rebuild skin
            PacketDistributor.sendToAllPlayers(new RebuildSkinPacket(player.getUUID()));
        }
    }


    @Override
    public int getSlotLimit(int slot) {
        return 1;
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        if (!(stack.getItem() instanceof Cloth cloth)) return false;
        return cloth.getClothingSlot() == slots[slot];
    }

    // IItemHandlerModifiable method - required for SlotItemHandler
    @Override
    public void setStackInSlot(int slot, @NotNull ItemStack stack) {
        if (slot < 0 || slot >= slots.length) return;

        if (stack.isEmpty()) {
            setData(getData().withSlot(slots[slot], ItemStack.EMPTY));
        } else {
            // Validate the item can go in this slot
            if (isItemValid(slot, stack)) {
                setData(getData().withSlot(slots[slot], stack.copyWithCount(1)));
            }
        }
    }

    private PlayerClothingData getData() {
        return player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());
    }

    private void setData(PlayerClothingData data) {
        player.setData(ClothesDataComponents.PLAYER_CLOTHING.get(), data);
    }
}