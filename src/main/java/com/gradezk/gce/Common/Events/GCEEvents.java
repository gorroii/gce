package com.gradezk.gce.Common.Events;

import com.gradezk.gce.Common.Caps.Player.*;
import com.gradezk.gce.Common.Items.Cloth;
import com.gradezk.gce.Common.Items.ClothItem;
import com.gradezk.gce.Common.Items.GCETags;
import com.gradezk.gce.Common.Items.ModItems;
import com.gradezk.gce.GCEMOD;
import com.gradezk.gce.Networking.GCENetwork;
import com.gradezk.gce.Networking.Packets.*;
import com.gradezk.gce.Utils.ClothesPacketUtils;
import com.gradezk.gce.Utils.EditorPacketUtil;
import com.gradezk.gce.Utils.HairScrunchieMapping;
import com.gradezk.gce.Utils.SkinUtils;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.network.PacketDistributor;

import static com.gradezk.gce.Utils.ClothesPacketUtils.sendAllClothesTo;
import static com.gradezk.gce.Utils.ClothesPacketUtils.sendClothesToAll;

@Mod.EventBusSubscriber(modid = GCEMOD.MOD_ID)
public class GCEEvents {
    @SubscribeEvent
    public static void onAttachCapabilitiesPlayer(AttachCapabilitiesEvent<Entity> event) {
        if (event.getObject() instanceof Player) {


            event.addCapability(new ResourceLocation(GCEMOD.MOD_ID, "gender"), new IGenderProvider());
            event.addCapability(new ResourceLocation(GCEMOD.MOD_ID, "editor"), new IEditorProvider());
            event.addCapability(new ResourceLocation(GCEMOD.MOD_ID, "inventory"), new ClothesProvider((Player) event.getObject()));
            event.addCapability(new ResourceLocation(GCEMOD.MOD_ID, "scrunchie"), new HairItemSlotProvider((Player) event.getObject()));


        }
    }
    @SubscribeEvent
    public static void onPlayerCloned(PlayerEvent.Clone event) {

        Player oldPlayer = event.getOriginal();
        Player newPlayer = event.getEntity();
        event.getOriginal().reviveCaps();
        String oldgender = oldPlayer.getCapability(IGenderProvider.Gender).map(gendercap -> gendercap.getGender()).orElse(null);
        String newgender = newPlayer.getCapability(IGenderProvider.Gender).map(gendercap -> gendercap.getGender()).orElse(null);
        CompoundTag clothesTag = oldPlayer.getCapability(ClothesProvider.CLOTHES_INVENTORY)
                .map(ClothesCaps::writeNBT)
                .orElse(new CompoundTag());




        oldPlayer.getCapability(IGenderProvider.Gender).ifPresent(oldCap ->
                newPlayer.getCapability(IGenderProvider.Gender).ifPresent(newCap ->
                        newCap.copyFrom(oldCap)
                )
        );
        if (event.getEntity() instanceof Player && event.getEntity().level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)){

            oldPlayer.getCapability(ClothesProvider.CLOTHES_INVENTORY).ifPresent(oldCap ->
                    newPlayer.getCapability(ClothesProvider.CLOTHES_INVENTORY).ifPresent(newCap ->
                            newCap.copyFrom(oldCap)
                    )
            );
            oldPlayer.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY).ifPresent(oldCap ->
                    newPlayer.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY).ifPresent(newCap ->
                            newCap.copyFrom(oldCap)
                    )
            );
        } else {
            ClothesPacketUtils.sendClothesToAll(oldPlayer);
            SkinUtils.ClearCache(newPlayer);
        }
        event.getOriginal().invalidateCaps();
    }
    @SubscribeEvent
    public static void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        player.getCapability(IGenderProvider.Gender).ifPresent(cap -> {
            // send gender to THIS client
            GCENetwork.INSTANCE.send(
                    PacketDistributor.PLAYER.with(() -> player),
                    new SyncGenderToClient(player.getUUID(), cap.getGender())
            );
        });

        sendAllClothesTo(player);
        sendClothesToAll(player);

        // FIX: Change sendToServer to send (this is server-side)
        CompoundTag clothesTag = player.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY)
                .map(HairItemSlotCap::writeNBT)
                .orElse(new CompoundTag());
        GCENetwork.INSTANCE.send(
                PacketDistributor.ALL.noArg(),
                new SyncHairItemSlotCapToAllClients(player.getUUID(), clothesTag)
        );
    }
    @SubscribeEvent
    public static void onPlayerJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer newPlayer) {
            // Sync all online players' data to the new player
            EditorPacketUtil.syncAllPlayersToNewPlayer(newPlayer);


        }
    }
    @SubscribeEvent
    public static void onPlayerDeath(LivingDropsEvent event) {
        if (event.getEntity() instanceof Player && !event.getEntity().level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            Player player = (Player) event.getEntity();
            player.getCapability(ClothesProvider.CLOTHES_INVENTORY).ifPresent(a -> {
                IItemHandler inventory = a.getInventory();
                for (int i = 0; i < inventory.getSlots(); ++i) {
                    ItemStack stack = inventory.getStackInSlot(i);
                    if (!stack.isEmpty() && stack.getItem() instanceof Cloth && ((Cloth) stack.getItem()).canDropOnDeath(player, stack) == true) {
                        player.drop(stack, true, true);
                        inventory.insertItem(i, ItemStack.EMPTY, false);
                    }
                }
            });
            player.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY).ifPresent(a -> {
                IItemHandler inventory = a.getScrunchie();
                ItemStack stack = inventory.getStackInSlot(0);
                if (!stack.isEmpty() && stack.getItem() instanceof Cloth && ((Cloth) stack.getItem()).canDropOnDeath(player, stack) == true) {
                    player.drop(stack, true, true);
                    inventory.insertItem(0, ItemStack.EMPTY, false);
                }

            });

        }
    }
    @SubscribeEvent
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack heldItem = player.getItemInHand(event.getHand());

        if (!heldItem.isEmpty()) {
            if (heldItem.getItem() instanceof ClothItem) {
                if (heldItem.is(GCETags.Items.IS_A_SCRUNCHIE)) {
                    // Only run on server
                    if (!player.level().isClientSide) {
                        player.getCapability(IEditorProvider.Editor).ifPresent(editorCap -> {
                            Integer currentHair = editorCap.getHair();

                            // Check if this hair type has a scrunchie variant
                            if (!HairScrunchieMapping.hasScrunchieVariant(currentHair)) {
                                return; // No variant, don't do anything
                            }

                            player.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY).ifPresent(a -> {
                                IItemHandler inventory = a.getScrunchie();
                                ItemStack stack = inventory.getStackInSlot(0);

                                if (stack.isEmpty()) {
                                    // IMPORTANT: Save current hair as oldhair BEFORE changing
                                    editorCap.setOldhair(currentHair);

                                    // Insert scrunchie
                                    inventory.insertItem(0, heldItem.getItem().getDefaultInstance(), false);
                                    heldItem.shrink(1);

                                    // Change to scrunchie hair
                                    Integer scrunchieHair = HairScrunchieMapping.getScrunchieHair(currentHair);
                                    editorCap.setHair(scrunchieHair);

                                    // Sync everything to all clients
                                    CompoundTag clothesTag = player.getCapability(HairItemSlotProvider.SCRUNCHIES_INVENTORY)
                                            .map(HairItemSlotCap::writeNBT)
                                            .orElse(new CompoundTag());
                                    GCENetwork.INSTANCE.send(
                                            PacketDistributor.ALL.noArg(),
                                            new SyncHairItemSlotCapToAllClients(player.getUUID(), clothesTag)
                                    );

                                    // Sync editor to all clients
                                    EditorPacketUtil.syncEditorToAllClients((ServerPlayer) player);
                                }
                            });
                        });
                    }
                }
            }
        }
    }
}