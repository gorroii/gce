package com.gradezk.gce.Common.Client.Screen;

import com.gradezk.gce.Common.Caps.Player.ClothesProvider;
import com.gradezk.gce.GCEMOD;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class InventoryScreen extends AbstractContainerScreen<InventoryMenu> {


    private static final ResourceLocation CLOTHES_INVENTORY_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/inventory.png");
    private static final ResourceLocation HAT_SLOT_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/hat.png");
    private static final ResourceLocation SHIRT_SLOT_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/shirt.png");
    private static final ResourceLocation PANTS_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/pants.png");
    private static final ResourceLocation SHOES_SLOT_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/shoes.png");
    private static final ResourceLocation BRA_SLOT_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/bra.png");
    private static final ResourceLocation JACKET_SLOT_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/jacket.png");
    private static final ResourceLocation GLOVES_SLOT_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/gloves.png");
    private static final ResourceLocation PANTIES_SLOT_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/panties.png");
    private static final ResourceLocation BELT_SLOT_LOCATION = new ResourceLocation(GCEMOD.MOD_ID, "textures/gui/container/belt.png");

    public InventoryScreen(InventoryMenu pMenu, Inventory pPlayerInventory, Component pTitle) {
        super(pMenu, pPlayerInventory, pTitle);
    }

    @Override
    protected void renderLabels(GuiGraphics pGuiGraphics, int pX, int pY) {

    }

    @Override
    public void render(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTicks) {
        super.render(pGuiGraphics, pMouseX, pMouseY, pPartialTicks);
        renderTooltip(pGuiGraphics, pMouseX,pMouseY);
    }

    @Override
    protected void renderBg(GuiGraphics pGuiGraphics, float pPartialTicks, int pX, int pY) {
        int relX = (this.width - this.imageWidth) / 2;
        int relY = (this.height - this.imageHeight) / 2;
        pGuiGraphics.blit(CLOTHES_INVENTORY_LOCATION, relX, relY, 0, 0, this.imageWidth, this.imageHeight);
        Minecraft.getInstance().player.getCapability(ClothesProvider.CLOTHES_INVENTORY).ifPresent(inv->{
            if(inv.getInventory().getStackInSlot(0).isEmpty()) {
                pGuiGraphics.blit(HAT_SLOT_LOCATION, relX + 44, relY + 8, 0, 0, 16, 16, 16, 16);
            }
            if(inv.getInventory().getStackInSlot(1).isEmpty()) {
                pGuiGraphics.blit(SHIRT_SLOT_LOCATION, relX + 44, relY + 26, 0, 0, 16, 16, 16, 16);
            }
            if(inv.getInventory().getStackInSlot(2).isEmpty()) {
                pGuiGraphics.blit(PANTS_LOCATION, relX + 44, relY + 44, 0, 0, 16, 16, 16, 16);
            }
            if(inv.getInventory().getStackInSlot(3).isEmpty()) {
                pGuiGraphics.blit(SHOES_SLOT_LOCATION, relX + 44, relY + 62, 0, 0, 16, 16, 16, 16);
            }
            if(inv.getInventory().getStackInSlot(4).isEmpty()) {
                pGuiGraphics.blit(BRA_SLOT_LOCATION, relX + 126, relY + 8, 0, 0, 16, 16, 16, 16);
            }
            if(inv.getInventory().getStackInSlot(5).isEmpty()) {
                pGuiGraphics.blit(JACKET_SLOT_LOCATION, relX + 126, relY + 26, 0, 0, 16, 16, 16, 16);
            }
            if(inv.getInventory().getStackInSlot(6).isEmpty()) {
                pGuiGraphics.blit(GLOVES_SLOT_LOCATION, relX + 144, relY + 26, 0, 0, 16, 16, 16, 16);
            }
            if(inv.getInventory().getStackInSlot(7).isEmpty()) {
                pGuiGraphics.blit(PANTIES_SLOT_LOCATION, relX + 126, relY + 44, 0, 0, 16, 16, 16, 16);
            }
            if(inv.getInventory().getStackInSlot(8).isEmpty()) {
                pGuiGraphics.blit(BELT_SLOT_LOCATION, relX + 126, relY + 62, 0, 0, 16, 16, 16, 16);
            }
        });
        net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(pGuiGraphics,relX + 92, relY+ 75, 30,(float) (relX +  51) - pX, (float) (relY + 75 - 50) - pY, this.minecraft.player);
    }
}