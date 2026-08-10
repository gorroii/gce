package org.gradezk.gce.AttachmentData;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

public record PlayerClothingData(
        ItemStack headSlot,
        ItemStack shirtSlot,
        ItemStack pantsSlot,
        ItemStack shoesSlot,
        ItemStack braSlot,
        ItemStack jacketSlot,
        ItemStack glovesSlot,
        ItemStack pantiesSlot,
        ItemStack beltSlot
) {
    public static final PlayerClothingData EMPTY = new PlayerClothingData(
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY,
            ItemStack.EMPTY
    );

    public static final Codec<PlayerClothingData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    ItemStack.OPTIONAL_CODEC.fieldOf("head").forGetter(PlayerClothingData::headSlot),
                    ItemStack.OPTIONAL_CODEC.fieldOf("shirt").forGetter(PlayerClothingData::shirtSlot),
                    ItemStack.OPTIONAL_CODEC.fieldOf("pants").forGetter(PlayerClothingData::pantsSlot),
                    ItemStack.OPTIONAL_CODEC.fieldOf("shoes").forGetter(PlayerClothingData::shoesSlot),
                    ItemStack.OPTIONAL_CODEC.fieldOf("bra").forGetter(PlayerClothingData::braSlot),
                    ItemStack.OPTIONAL_CODEC.fieldOf("jacket").forGetter(PlayerClothingData::jacketSlot),
                    ItemStack.OPTIONAL_CODEC.fieldOf("gloves").forGetter(PlayerClothingData::glovesSlot),
                    ItemStack.OPTIONAL_CODEC.fieldOf("panties").forGetter(PlayerClothingData::pantiesSlot),
                    ItemStack.OPTIONAL_CODEC.fieldOf("belt").forGetter(PlayerClothingData::beltSlot)
            ).apply(instance, PlayerClothingData::new)
    );

    // --- Slot Getters ---

    public ItemStack getSlot(GCEClothesSlot slot) {
        return switch (slot) {
            case HEAD -> this.headSlot;
            case SHIRT -> this.shirtSlot;
            case PANTS -> this.pantsSlot;
            case SHOES -> this.shoesSlot;
            case BRA -> this.braSlot;
            case JACKET -> this.jacketSlot;
            case GLOVES -> this.glovesSlot;
            case PANTIES -> this.pantiesSlot;
            case BELT -> this.beltSlot;
        };
    }

    // --- With Methods ---

    public PlayerClothingData withSlot(GCEClothesSlot slot, ItemStack stack) {
        return switch (slot) {
            case HEAD -> new PlayerClothingData(stack, shirtSlot, pantsSlot, shoesSlot, braSlot, jacketSlot, glovesSlot, pantiesSlot, beltSlot);
            case SHIRT -> new PlayerClothingData(headSlot, stack, pantsSlot, shoesSlot, braSlot, jacketSlot, glovesSlot, pantiesSlot, beltSlot);
            case PANTS -> new PlayerClothingData(headSlot, shirtSlot, stack, shoesSlot, braSlot, jacketSlot, glovesSlot, pantiesSlot, beltSlot);
            case SHOES -> new PlayerClothingData(headSlot, shirtSlot, pantsSlot, stack, braSlot, jacketSlot, glovesSlot, pantiesSlot, beltSlot);
            case BRA -> new PlayerClothingData(headSlot, shirtSlot, pantsSlot, shoesSlot, stack, jacketSlot, glovesSlot, pantiesSlot, beltSlot);
            case JACKET -> new PlayerClothingData(headSlot, shirtSlot, pantsSlot, shoesSlot, braSlot, stack, glovesSlot, pantiesSlot, beltSlot);
            case GLOVES -> new PlayerClothingData(headSlot, shirtSlot, pantsSlot, shoesSlot, braSlot, jacketSlot, stack, pantiesSlot, beltSlot);
            case PANTIES -> new PlayerClothingData(headSlot, shirtSlot, pantsSlot, shoesSlot, braSlot, jacketSlot, glovesSlot, stack, beltSlot);
            case BELT -> new PlayerClothingData(headSlot, shirtSlot, pantsSlot, shoesSlot, braSlot, jacketSlot, glovesSlot, pantiesSlot, stack);
        };
    }

    public boolean isEmpty() {
        return headSlot.isEmpty()
                && shirtSlot.isEmpty()
                && pantsSlot.isEmpty()
                && shoesSlot.isEmpty()
                && braSlot.isEmpty()
                && jacketSlot.isEmpty()
                && glovesSlot.isEmpty()
                && pantiesSlot.isEmpty()
                && beltSlot.isEmpty();
    }
}