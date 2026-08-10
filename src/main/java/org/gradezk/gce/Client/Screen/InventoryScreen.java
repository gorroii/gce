package org.gradezk.gce.Client.Screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
import org.gradezk.gce.gcemod;
public class InventoryScreen extends AbstractContainerScreen<InventoryMenu> {

    private static final ResourceLocation BACKGROUND =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/inventory.png");
    private static final ResourceLocation HAT =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/hat.png");
    private static final ResourceLocation SHIRT =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/shirt.png");
    private static final ResourceLocation PANTS =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/pants.png");
    private static final ResourceLocation SHOES =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/shoes.png");
    private static final ResourceLocation BRA =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/bra.png");
    private static final ResourceLocation JACKET =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/jacket.png");
    private static final ResourceLocation GLOVES =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/gloves.png");
    private static final ResourceLocation PANTIES =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/panties.png");
    private static final ResourceLocation BELT =
            ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/gui/container/belt.png");

    public InventoryScreen(InventoryMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
    }

    @Override
    protected void renderLabels(GuiGraphics pGuiGraphics, int pX, int pY) {
        // No labels
    }

    @Override
    public void render(GuiGraphics pGuiGraphics, int pMouseX, int pMouseY, float pPartialTicks) {
        super.render(pGuiGraphics, pMouseX, pMouseY, pPartialTicks);
        renderTooltip(pGuiGraphics, pMouseX, pMouseY);
    }

    @Override
    protected void renderBg(GuiGraphics pGuiGraphics, float pPartialTicks, int pX, int pY) {
        int relX = (this.width - this.imageWidth) / 2;
        int relY = (this.height - this.imageHeight) / 2;

        // Draw background
        pGuiGraphics.blit(BACKGROUND, relX, relY, 0, 0, this.imageWidth, this.imageHeight);

        // Get clothing data from attachment
        PlayerClothingData data = Minecraft.getInstance().player
                .getData(ClothesDataComponents.PLAYER_CLOTHING.get());

        // Draw slot icons only when slot is empty
        if (data.getSlot(GCEClothesSlot.HEAD).isEmpty())
            pGuiGraphics.blit(HAT, relX + 44, relY + 8, 0, 0, 16, 16, 16, 16);
        if (data.getSlot(GCEClothesSlot.SHIRT).isEmpty())
            pGuiGraphics.blit(SHIRT, relX + 44, relY + 26, 0, 0, 16, 16, 16, 16);
        if (data.getSlot(GCEClothesSlot.PANTS).isEmpty())
            pGuiGraphics.blit(PANTS, relX + 44, relY + 44, 0, 0, 16, 16, 16, 16);
        if (data.getSlot(GCEClothesSlot.SHOES).isEmpty())
            pGuiGraphics.blit(SHOES, relX + 44, relY + 62, 0, 0, 16, 16, 16, 16);
        if (data.getSlot(GCEClothesSlot.BRA).isEmpty())
            pGuiGraphics.blit(BRA, relX + 126, relY + 8, 0, 0, 16, 16, 16, 16);
        if (data.getSlot(GCEClothesSlot.JACKET).isEmpty())
            pGuiGraphics.blit(JACKET, relX + 126, relY + 26, 0, 0, 16, 16, 16, 16);
        if (data.getSlot(GCEClothesSlot.GLOVES).isEmpty())
            pGuiGraphics.blit(GLOVES, relX + 144, relY + 26, 0, 0, 16, 16, 16, 16);
        if (data.getSlot(GCEClothesSlot.PANTIES).isEmpty())
            pGuiGraphics.blit(PANTIES, relX + 126, relY + 44, 0, 0, 16, 16, 16, 16);
        if (data.getSlot(GCEClothesSlot.BELT).isEmpty())
            pGuiGraphics.blit(BELT, relX + 126, relY + 62, 0, 0, 16, 16, 16, 16);

        // Render player entity preview - corrected version
        // Using typical inventory screen positioning (like vanilla)
        // The render area is from x: leftPos+26 to leftPos+75, y: topPos+8 to topPos+78
        int entityX1 = relX + 65;      // left bound (was 26, now adjusted right by 34px)
        int entityY1 = relY + 8;       // top bound (keep same vertical positioning)
        int entityX2 = relX + 120;     // right bound (was 75, now adjusted right by 40px)
        int entityY2 = relY + 78;

        net.minecraft.client.gui.screens.inventory.InventoryScreen.renderEntityInInventoryFollowsMouse(
                pGuiGraphics,
                entityX1, entityY1,     // top-left of entity render area
                entityX2, entityY2,     // bottom-right of entity render area
                30,                     // scale
                0.0625f,               // yOffset - vertical adjustment
                (float) pX,            // mouse X position (screen coordinate)
                (float) pY,            // mouse Y position (screen coordinate)
                Minecraft.getInstance().player
        );
    }



}