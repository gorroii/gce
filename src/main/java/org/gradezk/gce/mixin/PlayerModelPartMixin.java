package org.gradezk.gce.mixin;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelPart;
import org.gradezk.gce.Utils.SkinUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes every second-layer part (hat, jacket, sleeves, pants) visible while an
 * editor preview skin is being rendered.
 *
 * <p>The editor draws a fresh {@link net.minecraft.client.player.RemotePlayer}
 * that is never spawned or synced, so its player-mode customisation byte stays
 * at the default {@code 0}. Vanilla then hides all outer-layer parts. During a
 * preview render the skin override is active, and the preview should always
 * show the full skin, so report every part as shown.</p>
 */
@Mixin(Player.class)
public abstract class PlayerModelPartMixin {

    @Inject(method = "isModelPartShown", at = @At("HEAD"), cancellable = true)
    private void gce$showAllPartsForPreview(PlayerModelPart part, CallbackInfoReturnable<Boolean> cir) {
        if (SkinUtils.getActivePreviewSkin() != null) {
            cir.setReturnValue(true);
        }
    }
}
