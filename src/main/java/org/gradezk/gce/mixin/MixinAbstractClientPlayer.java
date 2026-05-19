package org.gradezk.gce.mixin;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import org.gradezk.gce.gcemod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

@Mixin(AbstractClientPlayer.class)
public class MixinAbstractClientPlayer {

    ResourceLocation skin = ResourceLocation.fromNamespaceAndPath(gcemod.MODID, "textures/entity/player/skin_0.png");


    PlayerSkin mySkin = new PlayerSkin(skin,null,null,null, PlayerSkin.Model.SLIM, true );
    /**
     * @Gradezk
     * @To change the player skin
     */
    @Overwrite
    public PlayerSkin getSkin(){
        return mySkin;
    }

}
