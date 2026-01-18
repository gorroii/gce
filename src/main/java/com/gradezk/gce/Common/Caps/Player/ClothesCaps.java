package com.gradezk.gce.Common.Caps.Player;


import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Networking.Packets.ClearCachePacket;
import com.gradezk.gce.Networking.Packets.SyncClothesCap;
import com.gradezk.gce.Utils.ClothesPacketUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.PacketDistributor;

public class ClothesCaps {

    private IItemHandler inventory = new ItemStackHandler(9){
        @Override
        protected void onContentsChanged(int slot) {
            if (player != null && !player.level().isClientSide) {
                // Данные текущего игрока → всем
                ClothesPacketUtils.sendClothesToAll(player);

                // Сброс кеша скина
                GCENetwork.INSTANCE.send(
                        PacketDistributor.ALL.noArg(),
                        new ClearCachePacket(player.getUUID())
                );
            }
        }
    };
    private Player player;


    public ClothesCaps(Player player) {
        this.player = player;
    }

    public IItemHandler getInventory() {
        return inventory;
    }

    public void syncToAll(Level level) {
        level.players().forEach(playerEntity -> GCENetwork.INSTANCE.sendTo(new SyncClothesCap(writeNBT(), player.getId()), ((ServerPlayer) playerEntity).connection.connection, NetworkDirection.PLAY_TO_CLIENT));


    }




    public CompoundTag writeNBT() {
        CompoundTag tag = new CompoundTag();

        CompoundTag inventoryCompound = new CompoundTag();

        for (int i = 0; i < inventory.getSlots(); i++) {
            inventoryCompound.put(String.valueOf(i), inventory.getStackInSlot(i).serializeNBT());
        }

        tag.put("inventory", inventoryCompound);

        return tag;
    }

    public void readNBT(Tag tag) {
        if (!(tag instanceof CompoundTag compound) || !compound.contains("inventory", Tag.TAG_COMPOUND)) {
            return;
        }

        CompoundTag inventoryTag = compound.getCompound("inventory");


        for (int i = 0; i < inventory.getSlots(); i++) {
            inventory.extractItem(i, 1, false);
        }


        for (int i = 0; i < 9; i++) {
            String key = String.valueOf(i);
            if (inventoryTag.contains(key, Tag.TAG_COMPOUND)) {
                ItemStack stack = ItemStack.of(inventoryTag.getCompound(key));
                inventory.insertItem(i, stack, false); // ✅ Direct assignment
            }
            // If not present, remains EMPTY (already cleared above)
        }
    }
    public void copyFrom(ClothesCaps source) {
        this.inventory = source.inventory;

    }
}
