package com.gradezk.gce.Common.Client.Render;

import com.gradezk.gce.Common.Caps.Items.Clothes.ClothesStateProvider;
import com.gradezk.gce.Common.Caps.Player.ClothesProvider;
import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Utils.SkinUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;

import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

public class HairRenderLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {

    public static final ModelLayerLocation HAIR_8 = new ModelLayerLocation(
            new ResourceLocation("gce:textures/entity/player/hair/8.png"), "hair_8");
    public static final ModelLayerLocation HAIR_9 = new ModelLayerLocation(
            new ResourceLocation("gce:textures/entity/player/hair/9.png"), "hair_9");
    public static final ModelLayerLocation HAIR_7 = new ModelLayerLocation(
            new ResourceLocation("gce:textures/entity/player/hair/7.png"), "hair_7");

    private final Map<Integer, ModelPart> hairModels;

    public HairRenderLayer(RenderLayerParent<T, M> renderer, Map<Integer, ModelPart> hairModels) {
        super(renderer);
        this.hairModels = new HashMap<>(hairModels);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       T entity, float limbSwing, float limbSwingAmount, float partialTick,
                       float ageInTicks, float netHeadYaw, float headPitch) {

        if (!(entity instanceof AbstractClientPlayer player)) {
            return;
        }

        // Check if player has helmet/head armor equipped
        ItemStack headArmor = player.getItemBySlot(EquipmentSlot.HEAD);
        if (!headArmor.isEmpty()) {
            // Player has helmet - don't render hair
            return;
        }

        // Check if player has item in clothes inventory head slot (slot 0)
        AtomicBoolean hasHeadClothes = new AtomicBoolean(false);
        entity.getCapability(ClothesProvider.CLOTHES_INVENTORY).ifPresent(capi -> {
            IItemHandler inv = capi.getInventory();
            ItemStack headClothesStack = inv.getStackInSlot(0);
            if (!headClothesStack.isEmpty()) {
                hasHeadClothes.set(true);
            }
        });

        // If player has head clothes, don't render hair
        if (hasHeadClothes.get()) {
            return;
        }

        // Now render the hair
        entity.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
            int hairId = cap.getHair();
            ModelPart hairRoot = hairModels.get(hairId);

            // Check if hair model exists and entity is visible
            if (hairRoot == null || entity.isInvisible()) {
                return;
            }

            if (getParentModel() instanceof HumanoidModel<?> humanoidModel) {
                // Copy head pose
                if (hairRoot.hasChild("head")) {
                    hairRoot.getChild("head").copyFrom(humanoidModel.head);
                }

                // Get hair color from capability
                Color hairColor = cap.getHaircolor();
                if (hairColor == null) {
                    hairColor = new Color(0xD2A679); // Default color
                }

                // Get dynamically tinted texture using SkinUtils
                ResourceLocation hairTexture = SkinUtils.getOrCreateHairTexture(hairId, hairColor);

                VertexConsumer vertexConsumer = buffer.getBuffer(
                        RenderType.entityCutoutNoCull(hairTexture)
                );

                hairRoot.render(poseStack, vertexConsumer, packedLight,
                        OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
            }
        });
    }
}