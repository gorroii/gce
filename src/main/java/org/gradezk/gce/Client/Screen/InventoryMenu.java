package org.gradezk.gce.Client.Screen;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class InventoryMenu extends AbstractContainerMenu {

    private final Player player;
    private final ClothingItemHandler clothesHandler;

    // ---- Client constructor (called by MenuType) ----
    public InventoryMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, null);
    }

    // ---- Server constructor ----
    public InventoryMenu(int containerId, Inventory playerInventory, Object ignored) {
        super(GCEMenus.INVENTORY_MENU.get(), containerId);
        this.player = playerInventory.player;
        this.clothesHandler = new ClothingItemHandler(player);

        // Clothing slots
        addSlot(new ClothSlot(clothesHandler, 0, 44, 8, player));
        addSlot(new ClothSlot(clothesHandler, 1, 44, 26, player));
        addSlot(new ClothSlot(clothesHandler, 2, 44, 44, player));
        addSlot(new ClothSlot(clothesHandler, 3, 44, 62, player));
        addSlot(new ClothSlot(clothesHandler, 4, 126, 8, player));
        addSlot(new ClothSlot(clothesHandler, 5, 126, 26, player));
        addSlot(new ClothSlot(clothesHandler, 6, 144, 26, player));
        addSlot(new ClothSlot(clothesHandler, 7, 126, 44, player));
        addSlot(new ClothSlot(clothesHandler, 8, 126, 62, player));

        addPlayerSlots(playerInventory);
    }

    private void addPlayerSlots(Inventory playerInventory) {
        int yStart = 30 + 18 * 3;

        // Main inventory (3 rows)
        for (int row = 0; row < 3; ++row) {
            for (int col = 0; col < 9; ++col) {
                int x = 8 + col * 18;
                int y = row * 18 + yStart;
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, x, y));
            }
        }

        // Hotbar
        for (int col = 0; col < 9; ++col) {
            int x = 8 + col * 18;
            int y = yStart + 58;
            this.addSlot(new Slot(playerInventory, col, x, y));
        }
    }

    // Slot index layout:
    //   0-8:   Clothing slots
    //   9-35:  Player inventory
    //   36-44: Player hotbar
    @Override
    public ItemStack quickMoveStack(Player player, int quickMovedSlotIndex) {
        ItemStack quickMovedStack = ItemStack.EMPTY;
        Slot quickMovedSlot = this.slots.get(quickMovedSlotIndex);

        if (quickMovedSlot != null && quickMovedSlot.hasItem()) {
            ItemStack rawStack = quickMovedSlot.getItem();
            quickMovedStack = rawStack.copy();

            if (quickMovedSlotIndex < 9) {
                // Clothing slot → player inventory/hotbar
                if (!this.moveItemStackTo(rawStack, 9, 45, true)) {
                    return ItemStack.EMPTY;
                }
            } else if (quickMovedSlotIndex < 36) {
                // Player inventory → clothing slots first, then hotbar
                if (!this.moveItemStackTo(rawStack, 0, 9, false)) {
                    if (!this.moveItemStackTo(rawStack, 36, 45, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            } else {
                // Hotbar → clothing slots first, then player inventory
                if (!this.moveItemStackTo(rawStack, 0, 9, false)) {
                    if (!this.moveItemStackTo(rawStack, 9, 36, false)) {
                        return ItemStack.EMPTY;
                    }
                }
            }

            if (rawStack.isEmpty()) {
                quickMovedSlot.set(ItemStack.EMPTY);
            } else {
                quickMovedSlot.setChanged();
            }

            quickMovedSlot.onTake(player, rawStack);
        }

        return quickMovedStack;
    }

    @Override
    public boolean stillValid(Player pPlayer) {
        return true;
    }

    public ClothingItemHandler getClothesHandler() {
        return clothesHandler;
    }
}