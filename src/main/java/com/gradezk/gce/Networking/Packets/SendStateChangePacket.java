package com.gradezk.gce.Networking.Packets;

import com.gradezk.gce.Common.Caps.Items.Clothes.ClothesStateProvider;
import com.gradezk.gce.Common.Caps.Player.ClothesProvider;
import com.gradezk.gce.Common.Client.Screen.InventoryMenu;
import com.gradezk.gce.Common.Gson.ClothManager;
import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Utils.ClothesPacketUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.function.Supplier;

public class SendStateChangePacket implements SimplePacket<SendStateChangePacket> {
    @Override
    public void encode(SendStateChangePacket var1, FriendlyByteBuf var2) {

    }

    @Override
    public SendStateChangePacket decode(FriendlyByteBuf var1) {
        return new SendStateChangePacket();
    }

    @Override
    public void handle(SendStateChangePacket var1, Supplier<NetworkEvent.Context> var2) {
        var2.get().enqueueWork(() -> {
            Minecraft mc = Minecraft.getInstance();
            ServerPlayer player = var2.get().getSender();

            player.getCapability(ClothesProvider.CLOTHES_INVENTORY).ifPresent(cap -> {
                IItemHandler inv = cap.getInventory();
                ItemStack item4 = inv.getStackInSlot(4);
                ItemStack item5 = inv.getStackInSlot(5);
                if (item5 != ItemStack.EMPTY){

                    int state = item5.getCapability(ClothesStateProvider.State).map(statecap -> statecap.getState()).orElse(null);
                    if (state < ClothManager.getNumber(item5.getItem())) {
                        item5.getCapability(ClothesStateProvider.State).ifPresent(statecap -> statecap.setState(state + 1));



                    }
                    if (state == ClothManager.getNumber(item5.getItem())){
                        item5.getCapability(ClothesStateProvider.State).ifPresent(statecap -> statecap.setState(0));
                        if(ClothManager.getNumber(item5.getItem())!= 0){

                        }
                    }
                } else {
                    if (item4 != ItemStack.EMPTY){
                        int state = item4.getCapability(ClothesStateProvider.State).map(statecap -> statecap.getState()).orElse(null);
                        if (state < ClothManager.getNumber(item4.getItem())) {
                            item4.getCapability(ClothesStateProvider.State).ifPresent(statecap -> statecap.setState(state + 1));

                        }
                        if (state == ClothManager.getNumber(item4.getItem())){
                            item4.getCapability(ClothesStateProvider.State).ifPresent(statecap -> statecap.setState(0));

                        }

                    }


                }
                if (player != null && !player.level().isClientSide) {
                    // Данные текущего игрока → всем
                    ClothesPacketUtils.sendClothesToAll(player);

                    // Сброс кеша скина
                    GCENetwork.INSTANCE.send(
                            PacketDistributor.ALL.noArg(),
                            new ClearCachePacket(player.getUUID())
                    );
                }

            });


        });
        var2.get().setPacketHandled(true);
    }
}