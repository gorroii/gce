package com.gradezk.gce.Common.Caps.Player;

import net.minecraft.nbt.CompoundTag;

public class IGender {
    private String gender = "male";

    public String getGender() {
        return gender;
    }

    public void setGender(String gender) {
        this.gender = gender;
    }

    public void copyFrom(IGender source) {
        this.gender = source.gender;
    }

    public void saveNBTData(CompoundTag nbt) {
        nbt.putString("gender", gender);
    }

    public void loadNBTData(CompoundTag nbt) {
        gender = nbt.getString("gender");
    }
}
