package com.gradezk.gce.Common.Caps.Player;

import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Networking.Packets.ClearCachePacket;
import com.gradezk.gce.Utils.ClothesPacketUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.PacketDistributor;

public class HairItemSlotCap {
    private ItemStackHandler scrunchie = new ItemStackHandler(1);
    private Player player;

    public HairItemSlotCap(Player player) {
        this.player = player;
    }

    public IItemHandler getScrunchie() {
        return scrunchie;
    }

    public CompoundTag writeNBT() {
        CompoundTag tag = new CompoundTag();
        CompoundTag inventoryCompound = new CompoundTag();
        inventoryCompound.put("0", scrunchie.getStackInSlot(0).serializeNBT());
        tag.put("scrunchie", inventoryCompound);
        return tag;
    }

    public void readNBT(Tag tag) {
        if (!(tag instanceof CompoundTag compound) || !compound.contains("scrunchie", Tag.TAG_COMPOUND)) {
            return;
        }

        // FIX: Read from "scrunchie" not "inventory"
        CompoundTag inventoryTag = compound.getCompound("scrunchie");

        // Clear the slot
        scrunchie.extractItem(0, 64, false);

        // FIX: Read from "0" not "1"
        if (inventoryTag.contains("0", Tag.TAG_COMPOUND)) {
            ItemStack stack = ItemStack.of(inventoryTag.getCompound("0"));
            scrunchie.setStackInSlot(0, stack); // Use setStackInSlot for direct assignment
        }
    }

    public void copyFrom(HairItemSlotCap source) {
        // FIX: Copy the actual ItemStack, not the handler reference
        ItemStack sourceStack = source.scrunchie.getStackInSlot(0);
        this.scrunchie.setStackInSlot(0, sourceStack.copy());
    }
}