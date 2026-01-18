package com.gradezk.gce.Utils;

import com.gradezk.gce.Common.Caps.Player.HairItemSlotCap;
import com.gradezk.gce.Common.Caps.Player.HairItemSlotProvider;
import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Common.Caps.Player.IGenderProvider;
import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Networking.Packets.SyncEditorToAllClients;
import com.gradezk.gce.Networking.Packets.SyncGenderToClient;
import com.gradezk.gce.Networking.Packets.SyncHairItemSlotCap;
import com.gradezk.gce.Networking.Packets.SyncHairItemSlotCapToAllClients;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.PacketDistributor;

public class EditorPacketUtil {
    
    /**
     * Syncs the full editor data to all clients in the server
     * Use this when the player presses "Done" button
     */
    public static void syncEditorToAllClients(ServerPlayer player) {
        player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
            int skinColor = cap.getSkincolor() != null ? cap.getSkincolor().getRGB() : 0xD2A679;
            int hairColor = cap.getHaircolor() != null ? cap.getHaircolor().getRGB() : 0;
            int eyeColor = cap.getEyecolor() != null ? cap.getEyecolor().getRGB() : 0;
            
            GCENetwork.INSTANCE.send(
                PacketDistributor.ALL.noArg(),
                new SyncEditorToAllClients(
                    player.getUUID(),
                    cap.getDone(),
                    skinColor,
                    hairColor,
                    eyeColor,
                    cap.getHair(),
                    cap.getTattoo()
                )
            );
        });
        player.getCapability(IGenderProvider.Gender).ifPresent(cap -> {
            String gender = cap.getGender();


            GCENetwork.INSTANCE.send(
                    PacketDistributor.ALL.noArg(),
                    new SyncGenderToClient(
                            player.getUUID(),
                            gender
                    )
            );
        });
        CompoundTag clothesTag = player.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY)
                .map(HairItemSlotCap::writeNBT)
                .orElse(new CompoundTag());
        GCENetwork.INSTANCE.send(
                PacketDistributor.ALL.noArg(),
                new SyncHairItemSlotCapToAllClients(
                        player.getUUID(),clothesTag
                )
            );
    }

    /**
     * Syncs the full editor data to a specific client
     * Use this when a player joins the server
     */
    public static void syncEditorToClient(ServerPlayer sourcePlayer, ServerPlayer targetPlayer) {
        sourcePlayer.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
            int skinColor = cap.getSkincolor() != null ? cap.getSkincolor().getRGB() : 0xD2A679;
            int hairColor = cap.getHaircolor() != null ? cap.getHaircolor().getRGB() : 0xD2A679;
            int eyeColor = cap.getEyecolor() != null ? cap.getEyecolor().getRGB() : 0xD2A679;
            
            GCENetwork.INSTANCE.send(
                PacketDistributor.PLAYER.with(() -> targetPlayer),
                new SyncEditorToAllClients(
                    sourcePlayer.getUUID(),
                    cap.getDone(),
                    skinColor,
                    hairColor,
                    eyeColor,
                    cap.getHair(),
                    cap.getTattoo()
                )
            );

        });
        CompoundTag clothesTag = sourcePlayer.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY)
                .map(HairItemSlotCap::writeNBT)
                .orElse(new CompoundTag());

        GCENetwork.INSTANCE.send(
                PacketDistributor.PLAYER.with(() -> targetPlayer),
                new SyncHairItemSlotCap(
                        clothesTag, targetPlayer.getId()
                )
        );


        sourcePlayer.getCapability(IGenderProvider.Gender).ifPresent(cap -> {
            String gender = cap.getGender();


            GCENetwork.INSTANCE.send(
                    PacketDistributor.ALL.noArg(),
                    new SyncGenderToClient(
                            sourcePlayer.getUUID(),
                            gender
                    )
            );
        });
    }
    
    /**
     * Syncs all online players' editor data to a newly joined player
     * Call this in PlayerLoggedInEvent
     */
    public static void syncAllPlayersToNewPlayer(ServerPlayer newPlayer) {
        for (ServerPlayer onlinePlayer : newPlayer.getServer().getPlayerList().getPlayers()) {
            syncEditorToClient(onlinePlayer, newPlayer);
        }
    }
}