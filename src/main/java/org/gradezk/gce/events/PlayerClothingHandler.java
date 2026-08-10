package org.gradezk.gce.events;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.gradezk.gce.AttachmentData.ClothesDataComponents;
import org.gradezk.gce.AttachmentData.GCEClothesSlot;
import org.gradezk.gce.AttachmentData.PlayerClothingData;
// <-- adjust to wherever DISPLAY_BAR lives
import org.gradezk.gce.Init.Blocks.ModBlocks;
import org.gradezk.gce.Init.Item.ClothItem;
import org.gradezk.gce.Network.Packets.RebuildSkinPacket;
import org.gradezk.gce.Network.Packets.SyncClothingPacket;
import org.gradezk.gce.gcemod;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

@EventBusSubscriber(modid = gcemod.MODID, bus = EventBusSubscriber.Bus.GAME)
public class PlayerClothingHandler {

    private static final Logger LOGGER = LogUtils.getLogger();

    @SubscribeEvent
    public static void onRightClick(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack heldItem = player.getItemInHand(event.getHand());

        if (!(heldItem.getItem() instanceof ClothItem clothItem)) return;
        if (player.level().isClientSide()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;

        // ---------- NEW: skip if looking at a DisplayBarBlock ----------
        if (isLookingAtDisplayBar(player)) return;
        // ------------------------------------------------------------

        GCEClothesSlot slot = clothItem.getClothingSlot();
        PlayerClothingData data = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());
        ItemStack existing = data.getSlot(slot);

        if (!existing.isEmpty()) {
            dropOrGiveItem(player, existing.copy());
            sendMessage(player, Component.translatable("message.gce.replaced",
                    existing.getHoverName(),
                    Component.translatable("slot.cloth." + slot.getSerializedName())
            ).withStyle(style -> style.withColor(0xFFA500)));
        }

        PlayerClothingData newData = data.withSlot(slot, heldItem.copyWithCount(1));
        player.setData(ClothesDataComponents.PLAYER_CLOTHING.get(), newData);

        syncToClient(player, newData);
        sendRebuildSkin(player);

        if (!player.getAbilities().instabuild) {
            heldItem.shrink(1);
        }

        player.level().playSound(null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                SoundSource.PLAYERS,
                1.0F, 1.0F
        );

        sendMessage(player, Component.translatable("message.gce.equipped",
                Component.translatable("slot.cloth." + slot.getSerializedName())
        ).withStyle(style -> style.withColor(0x00FF00)));

        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onRightClickEmpty(PlayerInteractEvent.RightClickEmpty event) {
        Player player = event.getEntity();

        if (player.level().isClientSide()) return;
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        if (!player.isShiftKeyDown()) return;

        PlayerClothingData data = player.getData(ClothesDataComponents.PLAYER_CLOTHING.get());

        if (data.isEmpty()) {
            sendMessage(player, Component.translatable("message.gce.nothing_equipped")
                    .withStyle(style -> style.withColor(0xFF0000)));
            return;
        }

        for (GCEClothesSlot slot : GCEClothesSlot.values()) {
            ItemStack slotItem = data.getSlot(slot);
            if (!slotItem.isEmpty()) {
                dropOrGiveItem(player, slotItem.copy());
            }
        }

        player.setData(ClothesDataComponents.PLAYER_CLOTHING.get(), PlayerClothingData.EMPTY);

        syncToClient(player, PlayerClothingData.EMPTY);
        sendRebuildSkin(player);

        player.level().playSound(null,
                player.getX(), player.getY(), player.getZ(),
                SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                SoundSource.PLAYERS,
                1.0F, 0.8F
        );

        sendMessage(player, Component.translatable("message.gce.unequipped_all")
                .withStyle(style -> style.withColor(0xFF6600)));
    }

    /**
     * Checks whether the player's crosshair is currently over a DisplayBarBlock.
     * Use the player's block-reach attribute so creative/modified reach is respected.
     */
    private static boolean isLookingAtDisplayBar(Player player) {
        double reach = player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE);
        HitResult hit = player.pick(reach, 0.0F, false);

        if (hit.getType() == HitResult.Type.BLOCK && hit instanceof BlockHitResult blockHit) {
            BlockPos pos = blockHit.getBlockPos();
            BlockState state = player.level().getBlockState(pos);
            return state.is(ModBlocks.DISPLAY_BAR.get());
        }
        return false;
    }

    private static void syncToClient(Player player, PlayerClothingData data) {
        if (player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayer(serverPlayer, new SyncClothingPacket(player.getUUID(), data));
        }
    }

    private static void dropOrGiveItem(Player player, ItemStack stack) {
        boolean added = player.getInventory().add(stack);
        if (!added) {
            ItemEntity drop = new ItemEntity(
                    player.level(),
                    player.getX(),
                    player.getY() + 0.5,
                    player.getZ(),
                    stack
            );
            drop.setPickUpDelay(0);
            drop.setDeltaMovement(0, 0.2, 0);
            player.level().addFreshEntity(drop);
        }
    }

    private static void sendRebuildSkin(Player player) {
        if (player instanceof ServerPlayer serverPlayer) {
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(
                    serverPlayer,
                    new RebuildSkinPacket(serverPlayer.getUUID())
            );
        }
    }

    private static void sendMessage(Player player, Component message) {
        player.displayClientMessage(message, true);
    }
}