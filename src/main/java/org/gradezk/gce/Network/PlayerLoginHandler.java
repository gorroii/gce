package org.gradezk.gce.Network;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.gradezk.gce.gcemod;
import org.gradezk.gce.server.CreationManager;

@EventBusSubscriber(modid = gcemod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class PlayerLoginHandler {

    // Fires when a player logs in - sync all data to their client
    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer serverPlayer)) return;

        // First join: keep the player out of the world and let the client
        // finish character creation before anything else is synced.
        if (CreationManager.shouldGate(serverPlayer)) {
            CreationManager.begin(serverPlayer);
            return;
        }

        ServerSync.playerStateToSelf(serverPlayer);
    }

    // Fires when a player respawns - sync again because respawn creates a new entity
    @SubscribeEvent
    public static void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ServerSync.playerStateToSelf(serverPlayer);
        }
    }

    // Fires when a player changes dimension - sync again for same reason
    @SubscribeEvent
    public static void onPlayerChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer serverPlayer) {
            ServerSync.playerStateToSelf(serverPlayer);
        }
    }
}
