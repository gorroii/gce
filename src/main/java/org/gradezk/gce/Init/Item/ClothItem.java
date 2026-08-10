package org.gradezk.gce.Init.Item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import org.gradezk.gce.AttachmentData.GCEClothesSlot;

import org.gradezk.gce.gcemod;

import java.util.List;

public class ClothItem extends Item implements Cloth {

    private final GCEClothesSlot slot;

    public ClothItem(Properties properties, GCEClothesSlot slot) {
        super(properties.stacksTo(1));
        this.slot = slot;
    }

    @Override
    public GCEClothesSlot getClothingSlot() {
        return slot;
    }

    public ResourceLocation getTexture(String gender) {
        // Get the item's registry name
        ResourceLocation itemId = BuiltInRegistries.ITEM.getKey(this);

        if (itemId == null) {
            // Fallback in case item isnt registered yet
            return ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/entity/player/clothes/missing.png");
        }

        String path = itemId.getPath();
        String namespace = itemId.getNamespace();

        if (slot.isGenderSpecific()) {
            return ResourceLocation.fromNamespaceAndPath(namespace,
                "textures/entity/player/clothes/" + gender + "/" + path + ".png");
        } else {
            return ResourceLocation.fromNamespaceAndPath(namespace,
                "textures/entity/player/clothes/" + path + ".png");
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltipComponents, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltipComponents, flag);

        tooltipComponents.add(
            Component.translatable("tooltip.clothitem.slot")
                .withStyle(ChatFormatting.GRAY)
                .append(
                    Component.translatable("slot.cloth." + slot.getSerializedName())
                        .withStyle(ChatFormatting.YELLOW)
                )
        );
    }

}