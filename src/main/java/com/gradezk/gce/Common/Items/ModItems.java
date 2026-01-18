package com.gradezk.gce.Common.Items;

import com.gradezk.gce.GCEMOD;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, GCEMOD.MOD_ID);

    public static final RegistryObject<ClothItem> LOW_JEANS = ITEMS.register("low_jeans",
            () -> new ClothItem(new Item.Properties(),ClothesSlot.PANTS));
    public static final RegistryObject<ClothItem> RED_WINTER_SWEATER = ITEMS.register("red_winter_sweater",
            () -> new ClothItem(new Item.Properties(),ClothesSlot.SHIRT));
    public static final RegistryObject<ClothItem> RED_WINTER_SWEATER_LEGGINGS = ITEMS.register("red_winter_sweater_leggings",
            () -> new ClothItem(new Item.Properties(),ClothesSlot.PANTS));
    public static final RegistryObject<ClothItem> VAULT_DWELLER_TOP = ITEMS.register("vault_dweller_top",
            () -> new ClothItem(new Item.Properties(),ClothesSlot.SHIRT));
    public static final RegistryObject<ClothItem> VAULT_DWELLER_LEGGINGS = ITEMS.register("vault_dweller_leggings",
            () -> new ClothItem(new Item.Properties(),ClothesSlot.PANTS));


    public static void register(IEventBus eventBus){ITEMS.register(eventBus);}
}
