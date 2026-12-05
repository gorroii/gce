package org.gradezk.gce.mixin;

import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.gradezk.gce.server.CreationManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A player held outside the level must not be moved (the client keeps
 * reporting falling positions while the editor is up). Ignoring movement also
 * avoids the flying kick and any chunk tickets for a player that is not
 * spawned yet.
 */
@Mixin(ServerGamePacketListenerImpl.class)
public abstract class ServerGamePacketListenerMixin {

    @Shadow
    public ServerPlayer player;

    @Inject(method = "handleMovePlayer", at = @At("HEAD"), cancellable = true)
    private void gce$ignoreMovementWhileCreating(ServerboundMovePlayerPacket packet, CallbackInfo ci) {
        if (CreationManager.isPending(this.player)) {
            ci.cancel();
        }
    }
}
