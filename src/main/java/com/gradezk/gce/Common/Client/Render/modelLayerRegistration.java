package com.gradezk.gce.Common.Client.Render;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import static com.gradezk.gce.Common.Client.Render.HairRenderLayer.*;

@Mod.EventBusSubscriber(modid = "gce", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class modelLayerRegistration {

    @SubscribeEvent
    public static void registerLayerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        // Register layer definitions for each hair model
        event.registerLayerDefinition(HAIR_8, modelLayerRegistration::createHair1Layer);
        event.registerLayerDefinition(HAIR_9, modelLayerRegistration::createHair2Layer);
        event.registerLayerDefinition(HAIR_7, modelLayerRegistration::createHairLayer3);
        // Add more as needed
    }

    /**
     * Create the layer definition for hair style 1
     * In practice, you'd export this from Blockbench
     */
    public static LayerDefinition createHair1Layer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();

        PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-5.0F, -10.25F, -3.5F, 10.0F, 6.0F, 10.0F, new CubeDeformation(0.0F)), PartPose.offset(0.0F, 0.0F, 0.0F));

        return LayerDefinition.create(meshdefinition, 64, 64);
    }
    public static LayerDefinition createHairLayer3() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();


        PartDefinition head = partdefinition.addOrReplaceChild("head", CubeListBuilder.create(), PartPose.offset(0.0F, 7.0F, 2.25F));

        PartDefinition root_hair = head.addOrReplaceChild("root_hair", CubeListBuilder.create(), PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, -2.7489F, 0.1309F, 3.1416F));

        PartDefinition cube_r1 = root_hair.addOrReplaceChild("cube_r1", CubeListBuilder.create().texOffs(0, 16).addBox(-1.6562F, -16.3138F, 3.6675F, 2.0F, 11.0F, 2.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.4451F, -0.918F, -0.885F, -0.003F, 0.1209F, -0.0503F));

        PartDefinition tail_hair = root_hair.addOrReplaceChild("tail_hair", CubeListBuilder.create(), PartPose.offsetAndRotation(-1.1047F, -17.6768F, -0.3162F, -2.7524F, 0.0099F, 3.0916F));

        PartDefinition cube_r2 = tail_hair.addOrReplaceChild("cube_r2", CubeListBuilder.create().texOffs(0, 0).addBox(-2.6563F, -4.2238F, -6.8244F, 4.0F, 4.0F, 12.0F, new CubeDeformation(0.0F)), PartPose.offsetAndRotation(0.8063F, 2.2772F, 0.244F, -0.1776F, 0.1209F, -0.0503F));

        return LayerDefinition.create(meshdefinition, 32, 32);
    }

    /**
     * Create the layer definition for hair style 2
     */
    public static LayerDefinition createHair2Layer() {
        var meshDefinition = new net.minecraft.client.model.geom.builders.MeshDefinition();
        var partDefinition = meshDefinition.getRoot();

        // Create a head part for the hair
        var head = partDefinition.addOrReplaceChild("head",
                net.minecraft.client.model.geom.builders.CubeListBuilder.create()
                        .texOffs(0, 0)
                        .addBox(-4.0F, -8.0F, -4.0F, 8.0F, 8.0F, 8.0F,
                                new net.minecraft.client.model.geom.builders.CubeDeformation(0.5F)),
                net.minecraft.client.model.geom.PartPose.ZERO);

        // Add different hair style (example: long hair on sides)
        head.addOrReplaceChild("left_hair",
                net.minecraft.client.model.geom.builders.CubeListBuilder.create()
                        .texOffs(0, 16)
                        .addBox(3.0F, 0.0F, -2.0F, 2.0F, 10.0F, 4.0F,
                                new net.minecraft.client.model.geom.builders.CubeDeformation(0.0F)),
                net.minecraft.client.model.geom.PartPose.offset(0.0F, -4.0F, 0.0F));

        head.addOrReplaceChild("right_hair",
                net.minecraft.client.model.geom.builders.CubeListBuilder.create()
                        .texOffs(12, 16)
                        .addBox(-5.0F, 0.0F, -2.0F, 2.0F, 10.0F, 4.0F,
                                new net.minecraft.client.model.geom.builders.CubeDeformation(0.0F)),
                net.minecraft.client.model.geom.PartPose.offset(0.0F, -4.0F, 0.0F));

        return LayerDefinition.create(meshDefinition, 64, 64);
    }
}


