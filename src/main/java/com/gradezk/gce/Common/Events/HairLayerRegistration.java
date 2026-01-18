package com.gradezk.gce.Common.Events;

import com.gradezk.gce.Common.Client.Render.HairRenderLayer;
import com.gradezk.gce.GCEMOD;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Map;

import static com.gradezk.gce.Common.Client.Render.HairRenderLayer.*;

@Mod.EventBusSubscriber(modid = GCEMOD.MOD_ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class HairLayerRegistration {

    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        var modelSet = event.getEntityModels();

        // Build map of hair ID → baked ModelPart
        Map<Integer, ModelPart> hairParts = Map.of(
                8, modelSet.bakeLayer(HAIR_8),
                9, modelSet.bakeLayer(HAIR_9),
                7, modelSet.bakeLayer(HAIR_7)
                // Add more as needed: 3 → modelSet.bakeLayer(HAIR_3), etc.
        );

        // Add layer to both default (Steve) and slim (Alex) player skins
        for (String skinType : new String[]{"default", "slim"}) {
            PlayerRenderer renderer = event.getPlayerSkin(skinType);
            if (renderer != null) {
                renderer.addLayer(new HairRenderLayer<>(renderer, hairParts));
            }
        }

    }
}