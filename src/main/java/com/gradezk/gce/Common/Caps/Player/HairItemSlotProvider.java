package com.gradezk.gce.Common.Caps.Player;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.*;
import net.minecraftforge.common.util.LazyOptional;

public class HairItemSlotProvider  implements ICapabilityProvider, ICapabilitySerializable<CompoundTag> {

    public static final Capability<HairItemSlotCap> SCRUNCHIES_INVENTORY = CapabilityManager.get(new CapabilityToken<>(){});
    private final LazyOptional<HairItemSlotCap> scrunchie;

    public HairItemSlotProvider(Player player) {
        this.scrunchie = LazyOptional.of(() -> new HairItemSlotCap(player));
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> cap, Direction side) {
        if (cap == SCRUNCHIES_INVENTORY) {
            return scrunchie.cast();
        }
        return LazyOptional.empty();
    }

    @Override
    public CompoundTag serializeNBT() {
        return scrunchie.orElseThrow(() -> new IllegalArgumentException("Inventory must not be empty")).writeNBT();
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        scrunchie.orElseThrow(() -> new IllegalArgumentException("Inventory must not be empty!")).readNBT(nbt);
    }
}