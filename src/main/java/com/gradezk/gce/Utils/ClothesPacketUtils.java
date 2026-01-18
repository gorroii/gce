package com.gradezk.gce.Utils;

import com.gradezk.gce.Common.Caps.Player.ClothesCaps;
import com.gradezk.gce.Common.Caps.Player.ClothesProvider;
import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Networking.Packets.SyncClothesCap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.network.PacketDistributor;

public class ClothesPacketUtils {
    public static void sendClothesToAll(Player player) {
        CompoundTag clothesTag = player.getCapability(ClothesProvider.CLOTHES_INVENTORY)
                .map(ClothesCaps::writeNBT)
                .orElse(new CompoundTag());

        GCENetwork.INSTANCE.send(
                PacketDistributor.ALL.noArg(),
                new SyncClothesCap(clothesTag, player.getId())
        );


    }
    public static void sendAllClothesTo(Player target) {
        ServerLevel level = (ServerLevel) target.level();
        for (ServerPlayer other : level.players()) {
            CompoundTag clothesTag = other.getCapability(ClothesProvider.CLOTHES_INVENTORY)
                    .map(ClothesCaps::writeNBT)
                    .orElse(new CompoundTag());

            GCENetwork.INSTANCE.send(
                    PacketDistributor.PLAYER.with(() -> (ServerPlayer) target),
                    new SyncClothesCap(clothesTag, other.getId())
            );

        }
    }
}
