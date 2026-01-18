package com.gradezk.gce.Common.Caps.Player;

import net.minecraft.nbt.CompoundTag;

import java.awt.*;

public class IEditor {
    private Boolean done = false;
    private static final Color DEFAULT_COLOR = new Color(0xD2A679);

    private Color skincolor = DEFAULT_COLOR;
    private Color haircolor = DEFAULT_COLOR; // ← Initialize!
    private Color eyecolor = DEFAULT_COLOR;  // ← Initialize!

    private int hair = 0;
    private int oldhair = 0;
    private int tattoo = 0;

    // Getters
    public boolean getDone() {
        return done;
    }

    public Color getSkincolor() {
        return skincolor;
    }

    public Color getHaircolor() {
        return haircolor;
    }

    public Color getEyecolor() {
        return eyecolor;
    }

    public int getHair() {
        return hair;
    }
    public int getOldhair() {
        return oldhair;
    }

    public int getTattoo() {
        return tattoo;
    }



    // Setters
    public void setDone(boolean done) {
        this.done = done;
    }

    public void setOldhair(int oldhair) {
        this.oldhair = oldhair;
    }

    public void setSkincolor(Color skincolor) {
        this.skincolor = skincolor;
    }

    public void setHaircolor(Color haircolor) {
        this.haircolor = haircolor;
    }

    public void setEyecolor(Color eyecolor) {
        this.eyecolor = eyecolor;
    }

    public void setHair(int hair) {
        this.hair = hair;
    }

    public void setTattoo(int tattoo) {
        this.tattoo = tattoo;
    }

    // Copy from another IEditor instance
    public void copyFrom(IEditor source) {
        this.done = source.done;
        this.skincolor = source.skincolor;
        this.haircolor = source.haircolor;
        this.eyecolor = source.eyecolor;
        this.hair = source.hair;
        this.oldhair = source.oldhair;
        this.tattoo = source.tattoo;
    }

    // Save to NBT
    public void saveNBTData(CompoundTag nbt) {
        nbt.putBoolean("done", done);
        if (skincolor != null) {
            nbt.putInt("skincolor", skincolor.getRGB());
        }
        if (haircolor != null) {
            nbt.putInt("haircolor", haircolor.getRGB());
        }
        if (eyecolor != null) {
            nbt.putInt("eyecolor", eyecolor.getRGB());
        }
        nbt.putInt("hair", hair);
        nbt.putInt("tattoo", tattoo);
        nbt.putInt("oldhair", oldhair);
    }

    // Load from NBT
    public void loadNBTData(CompoundTag nbt) {
            done = nbt.getBoolean("done");
            skincolor = new Color(nbt.getInt("skincolor"));
            haircolor = new Color(nbt.getInt("haircolor"));
            eyecolor = new Color(nbt.getInt("eyecolor"));
            hair = nbt.getInt("hair");
            tattoo = nbt.getInt("tattoo");
            oldhair = nbt.getInt("oldhair");
    }
}