package org.gradezk.gce.Init.Item;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;

import org.gradezk.gce.Init.Blocks.ModBlocks;
import org.gradezk.gce.gcemod;

public class GCEItems{
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(gcemod.MODID);



    public static final DeferredItem<ClothItem> WHITE_SHIRT = ITEMS.register("white_shirt",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.SHIRT));
    public static final DeferredItem<ClothItem> BLACK_CLASSIC_JACKET = ITEMS.register("black_classic_jacket",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.JACKET));
    public static final DeferredItem<ClothItem> BLACK_CLASSIC_PANTS = ITEMS.register("black_classic_pants",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.PANTS));

    public static final DeferredItem<ClothItem> BLACK_SPORT_PANTS = ITEMS.register("black_sport_pants",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.PANTS));
    public static final DeferredItem<ClothItem> NEO_KITCH_DRESS = ITEMS.register("neo_kitch_dress",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.JACKET));
    public static final DeferredItem<ClothItem> MAID_OUTFIT_BOTTOM = ITEMS.register("maid_outfit_bottom",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.PANTS));
    public static final DeferredItem<ClothItem> PINK_SHORTS = ITEMS.register("pink_shorts",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.PANTS));

    public static final DeferredItem<ClothItem> ORANGE_RED_DRESS = ITEMS.register("orange_red_dress",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.JACKET));



    public static final DeferredHolder<Item, BlockItem> DISPLAY_BAR =
            ITEMS.registerItem("display_bar",
                    props -> new BlockItem(ModBlocks.DISPLAY_BAR.get(), props),
                    new Item.Properties());








    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
