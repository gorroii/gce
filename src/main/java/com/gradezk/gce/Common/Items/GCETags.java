package com.gradezk.gce.Common.Items;

import com.gradezk.gce.GCEMOD;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public class GCETags {
    public static class Items {

        // Custom tag for special items
        public static final TagKey<Item> IS_A_SCRUNCHIE = tag("is_a_scrunchie");




        private static TagKey<Item> tag(String name) {
            return ItemTags.create(new ResourceLocation(GCEMOD.MOD_ID, name));
        }
    }
}
