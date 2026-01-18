package com.gradezk.gce.Common.Client.Screen;


import com.gradezk.gce.Common.Items.Cloth;
import com.gradezk.gce.Common.Items.ClothesSlot;
import com.gradezk.gce.Utils.ClothesPacketUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.SlotItemHandler;

public class ClothSlot extends SlotItemHandler {

    private final Player player;
    private final ClothesSlot slot;

    public ClothSlot(IItemHandler pContainer, int pIndex, int pX, int pY, Player player) {
        super(pContainer, pIndex, pX, pY);
        this.player = player;
        this.slot = ClothesSlot.getFromID(pIndex);
    }

    @Override
    public boolean mayPlace(ItemStack pStack) {
        return pStack.getItem() instanceof Cloth && ((Cloth) pStack.getItem()).getSlot() == slot;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (!player.level().isClientSide) {
            ClothesPacketUtils.sendClothesToAll(player);
            ClothesPacketUtils.sendAllClothesTo(player);
            }
        }
    }

