package org.gradezk.gce.Client.Screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.AttachmentData.PlayerClothingData;

@EventBusSubscriber(modid = "gce", bus = EventBusSubscriber.Bus.GAME, value = Dist.CLIENT)
public class ClothingDebugHud {
    public static boolean visible = true;

    @SubscribeEvent
    public static void onRenderGuiLayer(RenderGuiLayerEvent.Post event) {
        if (!event.getName().equals(VanillaGuiLayers.HOTBAR)) return;

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (!visible) return;

        GuiGraphics graphics = event.getGuiGraphics();
        int x = 5;
        int y = 5;
        int lineHeight = 10;
        int boxWidth = 170;

        // ---- Clothing Panel ----
        PlayerClothingData clothingData = mc.player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());

        int clothingBoxHeight = 14 + (GCEClothesSlot.values().length * lineHeight);
        graphics.fill(x - 2, y - 2, x + boxWidth, y + clothingBoxHeight, 0x88000000);

        graphics.drawString(mc.font, "§e=== Clothing Slots ===", x, y, 0xFFFFFF, false);
        y += lineHeight + 2;

        for (GCEClothesSlot slot : GCEClothesSlot.values()) {
            ItemStack item = clothingData.getSlot(slot);
            String slotName = "§7" + slot.getSerializedName() + ": ";
            String itemName = item.isEmpty() ? "§8EMPTY" : "§a" + item.getHoverName().getString();
            graphics.drawString(mc.font, slotName + itemName, x, y, 0xFFFFFF, false);
            y += lineHeight;
        }

        // Gap between panels
        y += 6;

        // ---- IEditor Panel ----
        IEditor editorData = mc.player.getData(ClothesDataComponents.PLAYER_EDITOR.get());

        int editorBoxHeight = 14 + (6 * lineHeight);
        graphics.fill(x - 2, y - 2, x + boxWidth, y + editorBoxHeight, 0x88000000);

        graphics.drawString(mc.font, "§b=== Character Editor ===", x, y, 0xFFFFFF, false);
        y += lineHeight + 2;

        // Done status
        graphics.drawString(mc.font,
                editorData.isDone() ? "§adone: true" : "§cdone: false",
                x, y, 0xFFFFFF, false);
        y += lineHeight;

        // Skin color swatch
        drawColorRow(graphics, mc, "skin color", editorData.getSkinColor(), editorData.getSkinColorHex(), x, y);
        y += lineHeight;

        // Hair color swatch
        drawColorRow(graphics, mc, "hair color", editorData.getHairColor(), editorData.getHairColorHex(), x, y);
        y += lineHeight;

        // Eye color swatch
        drawColorRow(graphics, mc, "eye color ", editorData.getEyeColor(), editorData.getEyeColorHex(), x, y);
        y += lineHeight;

        // Hair style index
        graphics.drawString(mc.font, "§7hair style: §f" + editorData.getHair(), x, y, 0xFFFFFF, false);
        y += lineHeight;

        // Hair style index
        graphics.drawString(mc.font, "§7gender: §f" + editorData.getGender(), x, y, 0xFFFFFF, false);
        y += lineHeight;

        // Old hair style index
        graphics.drawString(mc.font, "§7prev style: §f" + editorData.getOldHair(), x, y, 0xFFFFFF, false);
    }

    // Helper to draw label + colored square + hex value
    private static void drawColorRow(GuiGraphics graphics, Minecraft mc, String label, int color, String hex, int x, int y) {
        graphics.drawString(mc.font, "§7" + label + ": ", x, y, 0xFFFFFF, false);
        int swatchX = x + mc.font.width(label + ": ") + 2;
        // Outline
        graphics.fill(swatchX - 1, y - 1, swatchX + 9, y + 9, 0xFF000000);
        // Color fill
        graphics.fill(swatchX, y, swatchX + 8, y + 8, 0xFF000000 | color);
        // Hex text in the actual color
        graphics.drawString(mc.font, hex, swatchX + 12, y, 0xFF000000 | color, false);
    }
}