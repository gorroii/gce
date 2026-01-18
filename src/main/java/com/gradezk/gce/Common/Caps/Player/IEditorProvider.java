package com.gradezk.gce.Common.Caps.Player;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class IEditorProvider implements ICapabilityProvider, INBTSerializable<CompoundTag> {
    // Register the capability
    public static Capability<IEditor> Editor = CapabilityManager.get(new CapabilityToken<>() {});

    private IEditor editor = null;
    private final LazyOptional<IEditor> optional = LazyOptional.of(this::createEditor);

    private IEditor createEditor() {
        if (editor == null) {
            editor = new IEditor();
        }
        return editor;
    }

    @Override
    public @NotNull <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == Editor) {
            return optional.cast();
        }
        return LazyOptional.empty();
    }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag nbt = new CompoundTag();
        createEditor().saveNBTData(nbt);
        return nbt;
    }

    @Override
    public void deserializeNBT(CompoundTag nbt) {
        createEditor().loadNBTData(nbt);
    }

    // Call this when the provider is being invalidated (e.g., entity death)

}
