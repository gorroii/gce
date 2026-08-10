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



    public static final DeferredItem<ClothItem> YUJI_JACKET_GREEN = ITEMS.register("yuji_jacket_green",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.JACKET));

    public static final DeferredItem<ClothItem> YUJI_JEANS_GREEN = ITEMS.register("yuji_jeans_green",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.PANTS));

    public static final DeferredItem<ClothItem> YUJI_BOOTS = ITEMS.register("yuji_boots",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.SHOES));

    public static final DeferredItem<ClothItem> JJK_JACKET = ITEMS.register("jujutsu_jacket",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.JACKET));

    public static final DeferredItem<ClothItem> WHITE_SHIRT = ITEMS.register("white_shirt",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.SHIRT));

    public static final DeferredItem<ClothItem> THIGH_HIGHS = ITEMS.register("thigh_highs",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.PANTIES));

    public static final DeferredItem<ClothItem> JUJUTSU_SKIRT = ITEMS.register("jujutsu_skirt",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.PANTS));
    public static final DeferredItem<ClothItem> DRESS = ITEMS.register("dress",
            () -> new ClothItem(new Item.Properties(), GCEClothesSlot.JACKET));

    public static final DeferredHolder<Item, BlockItem> DISPLAY_BAR =
            ITEMS.registerItem("display_bar",
                    props -> new BlockItem(ModBlocks.DISPLAY_BAR.get(), props),
                    new Item.Properties());








    public static void register(IEventBus eventBus) {
        ITEMS.register(eventBus);
    }
}
