package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Player.HairItemSlotCap;
import com.gradezk.gce.Common.Caps.Player.HairItemSlotProvider;
import com.gradezk.gce.Common.Caps.Player.IEditorProvider;
import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Utils.EditorPacketUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;

public class TieHairPacket implements SimplePacket<TieHairPacket> {
    // Server-side cooldown map
    private static final Map<UUID, Long> SERVER_COOLDOWNS = new HashMap<>();
    private static final long SERVER_COOLDOWN_MS = 100;

    // Client-side cooldown
    private static long lastClientAction = 0;
    private static final long CLIENT_COOLDOWN_MS = 100;

    public static boolean isOnCooldown() {
        long currentTime = System.currentTimeMillis();
        if (currentTime - lastClientAction < CLIENT_COOLDOWN_MS) {
            return true;
        }
        lastClientAction = currentTime;
        return false;
    }

    @Override
    public void encode(TieHairPacket var1, FriendlyByteBuf var2) {

    }

    @Override
    public TieHairPacket decode(FriendlyByteBuf var1) {
        return new TieHairPacket();
    }

    @Override
    public void handle(TieHairPacket var1, Supplier<NetworkEvent.Context> var2) {
        var2.get().enqueueWork(() -> {
            ServerPlayer player = var2.get().getSender();
            if (player != null) {
                UUID playerUUID = player.getUUID();
                long currentTime = System.currentTimeMillis();

                // Server-side cooldown check
                if (SERVER_COOLDOWNS.containsKey(playerUUID)) {
                    long lastActionTime = SERVER_COOLDOWNS.get(playerUUID);
                    if (currentTime - lastActionTime < SERVER_COOLDOWN_MS) {
                        return; // Still on cooldown
                    }
                }

                SERVER_COOLDOWNS.put(playerUUID, currentTime);
                SERVER_COOLDOWNS.entrySet().removeIf(entry ->
                        currentTime - entry.getValue() > 60000
                );

                Integer oldtype = player.getCapability(IEditorProvider.Editor)
                        .map(cap -> cap.getOldhair())
                        .orElse(null);

                player.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY).ifPresent(a -> {
                    IItemHandler inventory = a.getScrunchie();
                    ItemStack stack = inventory.getStackInSlot(0);
                    if (!stack.isEmpty()) {
                        inventory.extractItem(0, 64, false);
                        player.addItem(stack.copy());
                        player.getCapability(IEditorProvider.Editor).ifPresent(cap -> {
                            cap.setHair(oldtype);
                        });

                        CompoundTag clothesTag = player.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY)
                                .map(HairItemSlotCap::writeNBT)
                                .orElse(new CompoundTag());
                        GCENetwork.INSTANCE.send(
                                PacketDistributor.ALL.noArg(),
                                new SyncHairItemSlotCapToAllClients(player.getUUID(), clothesTag)
                        );

                        // Sync editor data to all clients
                        EditorPacketUtil.syncEditorToAllClients(player);
                    }
                });
            }
        });
        var2.get().setPacketHandled(true);
    }
}