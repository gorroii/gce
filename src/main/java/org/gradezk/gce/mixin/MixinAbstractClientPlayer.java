package org.gradezk.gce.mixin;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.Utils.GceTextures;
import org.gradezk.gce.Utils.SkinUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

@Mixin(AbstractClientPlayer.class)
public abstract class MixinAbstractClientPlayer {

    @Unique
    private static final ResourceLocation FALLBACK_MALE = GceTextures.skin("male");
    @Unique
    private static final ResourceLocation FALLBACK_FEMALE = GceTextures.skin("female");

    /**
     * @author
     * @reason
     */
    @Overwrite
    public PlayerSkin getSkin() {
        AbstractClientPlayer self = (AbstractClientPlayer)(Object) this;

        try {
            if (Minecraft.getInstance().level == null) {
                return gce$makeFallbackSkin(self);
            }

            ResourceLocation previewSkin = SkinUtils.getActivePreviewSkin();
            if (previewSkin != null) {
                return new PlayerSkin(previewSkin, null, null, null, gce$getModel(self), true);
            }

            ResourceLocation customSkin = SkinUtils.getOrCreateSkin(self.getUUID());

            if (customSkin == null) {
                return gce$makeFallbackSkin(self);
            }

            PlayerSkin.Model model = gce$getModel(self);

            // Return the custom skin
            return new PlayerSkin(customSkin, null, null, null, model, true);

        } catch (Exception e) {
            return new PlayerSkin(FALLBACK_MALE, null, null, null, PlayerSkin.Model.WIDE, true);
        }
    }

    @Unique
    private static PlayerSkin gce$makeFallbackSkin(AbstractClientPlayer player) {
        try {
            IEditor editor = player.getData(ClothesDataComponents.PLAYER_EDITOR.get());
            ResourceLocation loc = editor.isFemale() ? FALLBACK_FEMALE : FALLBACK_MALE;
            PlayerSkin.Model model = editor.isFemale() ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE;
            return new PlayerSkin(loc, null, null, null, model, true);
        } catch (Exception e) {
            return new PlayerSkin(FALLBACK_MALE, null, null, null, PlayerSkin.Model.WIDE, true);
        }
    }

    @Unique
    private static PlayerSkin.Model gce$getModel(AbstractClientPlayer player) {
        try {
            IEditor editor = player.getData(ClothesDataComponents.PLAYER_EDITOR.get());
            return editor.isFemale() ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE;
        } catch (Exception e) {
            return PlayerSkin.Model.WIDE;
        }
    }
}
