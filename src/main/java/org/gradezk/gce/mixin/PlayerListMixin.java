package org.gradezk.gce.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import org.gradezk.gce.server.CreationManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Keeps a first-join player out of the level until character creation is
 * accepted. Everything else in {@code placeNewPlayer} still runs, so the
 * client receives its login packet, position and level info and can render
 * the editor while no player entity exists in the world.
 */
@Mixin(PlayerList.class)
public abstract class PlayerListMixin {

    @Redirect(
            method = "placeNewPlayer",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/server/level/ServerLevel;addNewPlayer(Lnet/minecraft/server/level/ServerPlayer;)V"
            )
    )
    private void gce$gateFirstJoin(ServerLevel level, ServerPlayer player) {
        if (CreationManager.shouldGate(player)) {
            // Intentionally not added to the level. CreationManager.begin()
            // runs from PlayerLoggedInEvent and sends the creation packet.
            return;
        }
        level.addNewPlayer(player);
    }
}
