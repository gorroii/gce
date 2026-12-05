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

        // Draw slot placeholder icons only when the slot is empty
        for (GCEClothesSlot slot : GCEClothesSlot.values()) {
            if (data.getSlot(slot).isEmpty()) {
                pGuiGraphics.blit(slot.getIcon(), relX + slot.getGuiX(), relY + slot.getGuiY(),
                        0, 0, 16, 16, 16, 16);
            }
        }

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