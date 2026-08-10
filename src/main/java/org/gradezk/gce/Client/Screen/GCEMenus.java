package org.gradezk.gce.Client.Screen;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.gradezk.gce.gcemod;

import java.util.function.Supplier;

public class GCEMenus {
    public static final DeferredRegister<MenuType<?>> MENUS =
            DeferredRegister.create(Registries.MENU, gcemod.MODID);

    public static final Supplier<MenuType<InventoryMenu>> INVENTORY_MENU =
            MENUS.register("inventory_menu",
                    () -> new MenuType<>(InventoryMenu::new, net.minecraft.world.flag.FeatureFlags.DEFAULT_FLAGS));

    public static void register(IEventBus bus) {
        MENUS.register(bus);
    }
}