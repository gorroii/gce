package org.gradezk.gce.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import org.gradezk.gce.Client.EditorLock;
import org.gradezk.gce.figura.client.FiguraAvatarRegistry;
import org.gradezk.gce.figura.client.FiguraPlayerModel;
import org.gradezk.gce.figura.model.VanillaModelData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Renders Figura avatars on players right after the vanilla model has been
 * posed, and optionally hides the vanilla body so the custom model replaces it.
 */
@Mixin(LivingEntityRenderer.class)
public abstract class FiguraLivingEntityRendererMixin {

    @Unique
    private Deque<Object[]> gce$savedVisibility;

    @Unique
    private Deque<Object[]> gce$visibilityStack() {
        if (gce$savedVisibility == null) {
            gce$savedVisibility = new ArrayDeque<>();
        }
        return gce$savedVisibility;
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V",
                    shift = At.Shift.AFTER))
    private void gce$renderFigura(LivingEntity entity, float entityYaw, float partialTick,
                                  PoseStack poseStack, MultiBufferSource buffer, int light,
                                  CallbackInfo ci) {
        if (!(entity instanceof AbstractClientPlayer player)) {
            return;
        }
        FiguraPlayerModel avatar = FiguraAvatarRegistry.getModel(player);
        if (avatar == null) {
            return;
        }

        boolean preview = EditorLock.isPreviewRendering();
        LivingEntityRenderer<?, ?> renderer = (LivingEntityRenderer<?, ?>) (Object) this;
        EntityModel<?> model = renderer.getModel();

        VanillaModelData vanilla = new VanillaModelData();
        vanilla.update(model);

        // Build the exact matrix FiguraAvatar.render will use for this model:
        // the renderer's live pose (camera-relative, with every vanilla
        // transform already baked in) converted to world space, followed by the
        // same compensation the renderer applies on top of it. Physics geometry
        // is in avatar-model units, so this is the only transform it needs.
        // GUI previews reuse this renderer with a non-world pose, so only the
        // level pass supplies it (null = build a world transform from the entity).
        org.joml.Matrix4f avatarToWorld = null;
        if (org.gradezk.gce.figura.client.FiguraRenderState.isRenderingLevel()) {
            net.minecraft.world.phys.Vec3 camera =
                    Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
            avatarToWorld = new org.joml.Matrix4f()
                    .translation((float) camera.x, (float) camera.y, (float) camera.z)
                    .mul(poseStack.last().pose())
                    .translate(0f, 1.5f, 0f)
                    .rotateZ((float) Math.PI)
                    .scale(1f / 16f);
        }

        avatar.update(player, vanilla, player.tickCount + partialTick, partialTick,
                avatarToWorld);

        if (!preview && avatar.hideVanilla() && model instanceof PlayerModel<?> playerModel) {
            gce$visibilityStack().push(new Object[]{playerModel, readVisibility(playerModel)});
            setVisible(playerModel, false);
        }

        // In the editor preview only overlays/hair are drawn so the GCE body and
        // skin preview stay visible underneath them.
        avatar.render(player, poseStack, buffer, light, OverlayTexture.NO_OVERLAY, 1.0f, vanilla, !preview);
    }

    @Inject(
            method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"))
    private void gce$restoreVanilla(LivingEntity entity, float entityYaw, float partialTick,
                                    PoseStack poseStack, MultiBufferSource buffer, int light,
                                    CallbackInfo ci) {
        Deque<Object[]> stack = gce$visibilityStack();
        if (stack.isEmpty()) {
            return;
        }
        Object[] saved = stack.pop();
        if (saved[0] instanceof PlayerModel<?> model && saved[1] instanceof boolean[] visibility) {
            restoreVisibility(model, visibility);
        }
    }

    @Unique
    private static boolean[] readVisibility(PlayerModel<?> model) {
        return new boolean[]{
                model.head.visible, model.body.visible,
                model.rightArm.visible, model.leftArm.visible,
                model.rightLeg.visible, model.leftLeg.visible,
                model.hat.visible, model.jacket.visible,
                model.leftSleeve.visible, model.rightSleeve.visible,
                model.leftPants.visible, model.rightPants.visible
        };
    }

    @Unique
    private static void restoreVisibility(PlayerModel<?> model, boolean[] v) {
        model.head.visible = v[0];
        model.body.visible = v[1];
        model.rightArm.visible = v[2];
        model.leftArm.visible = v[3];
        model.rightLeg.visible = v[4];
        model.leftLeg.visible = v[5];
        model.hat.visible = v[6];
        model.jacket.visible = v[7];
        model.leftSleeve.visible = v[8];
        model.rightSleeve.visible = v[9];
        model.leftPants.visible = v[10];
        model.rightPants.visible = v[11];
    }

    @Unique
    private static void setVisible(PlayerModel<?> model, boolean visible) {
        model.head.visible = visible;
        model.body.visible = visible;
        model.rightArm.visible = visible;
        model.leftArm.visible = visible;
        model.rightLeg.visible = visible;
        model.leftLeg.visible = visible;
        model.hat.visible = visible;
        model.jacket.visible = visible;
        model.leftSleeve.visible = visible;
        model.rightSleeve.visible = visible;
        model.leftPants.visible = visible;
        model.rightPants.visible = visible;
    }
}
