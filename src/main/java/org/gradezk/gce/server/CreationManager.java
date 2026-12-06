package org.gradezk.gce.server;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.IEditor;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
import org.gradezk.gce.Network.Packets.StartCreationPacket;
import org.gradezk.gce.Network.ServerSync;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side first-join gate. A player whose editor data is not marked done
 * is kept out of the level entirely (the entity is never added by
 * {@code PlayerListMixin}) until they accept the character sheet. Finishing
 * respawns them through vanilla's supported entity-replacement path.
 */
public final class CreationManager {

    private static final Set<UUID> pending = ConcurrentHashMap.newKeySet();

    private CreationManager() {
    }

    /** Login-time check: should this player go through creation? */
    public static boolean shouldGate(ServerPlayer player) {
        return !player.getData(ClothesDataComponents.PLAYER_EDITOR.get()).isDone();
    }

    /** True while the player is being held outside the world. */
    public static boolean isPending(ServerPlayer player) {
        return pending.contains(player.getUUID());
    }

    public static void begin(ServerPlayer player) {
        if (!shouldGate(player)) {
            return;
        }

        pending.add(player.getUUID());
        // Belt and braces: even if a later patch path adds the entity, it stays
        // out of sight and out of physics.
        player.setInvisible(true);
        player.setNoGravity(true);
        player.setInvulnerable(true);
        player.setDeltaMovement(0.0, 0.0, 0.0);

        PacketDistributor.sendToPlayer(player, new StartCreationPacket());
    }

    /**
     * Applies the accepted sheet. When the player was gated, replaces the
     * entity with a fresh, normally spawned one at the world spawn.
     */
    public static void finish(ServerPlayer player, IEditor data) {
        IEditor finalData = data.withDone(true);
        boolean wasPending = pending.remove(player.getUUID());

        player.setData(ClothesDataComponents.PLAYER_EDITOR.get(), finalData);

        if (!wasPending) {
            // Re-opened via the keybind after creation: nothing to respawn.
            sync(player, finalData);
            return;
        }

        ServerPlayer spawned = player.server.getPlayerList()
                .respawn(player, false, Entity.RemovalReason.DISCARDED);

        // PlayerList.respawn() only copies the old connection onto the new
        // player; it leaves the listener's own {@code player} field pointing at
        // the discarded one. Vanilla callers reassign it right after respawn
        // (handleClientCommand), and we must do the same: otherwise movement,
        // gravity and chunk tracking keep driving the old entity - which was
        // left with noGravity/invulnerable - so the client appears to hover.
        if (spawned.connection != null) {
            spawned.connection.player = spawned;
        }

        spawned.setData(ClothesDataComponents.PLAYER_EDITOR.get(), finalData);
        spawned.setInvisible(false);
        spawned.setNoGravity(false);
        spawned.setInvulnerable(false);
        spawned.setHealth(spawned.getMaxHealth());

        ServerLevel level = spawned.serverLevel();
        BlockPos spawn = level.getSharedSpawnPos();
        spawned.teleportTo(level,
                spawn.getX() + 0.5,
                spawn.getY() + 0.1,
                spawn.getZ() + 0.5,
                level.getSharedSpawnAngle(),
                0.0F);
        level.getChunkSource().move(spawned);

        sync(spawned, finalData);
    }

    private static void sync(ServerPlayer player, IEditor data) {
        PlayerClothingData clothing = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());

        ServerSync.editorToSelf(player, data);
        ServerSync.clothingToSelf(player, clothing);
        ServerSync.rebuildSkin(player);
    }
}
