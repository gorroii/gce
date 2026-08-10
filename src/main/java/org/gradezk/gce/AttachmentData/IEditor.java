package org.gradezk.gce.AttachmentData;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.ArrayList;
import java.util.List;

public class IEditor {

    public static final int DEFAULT_COLOR_SKIN = 0xD2A679;
    public static final int DEFAULT_COLOR_HAIR = 0xD2A679;
    public static final int DEFAULT_COLOR_EYE  = 0xD2A679;
    public static final String DEFAULT_GENDER  = "female";

    public static final IEditor DEFAULT = new IEditor(
            false,
            DEFAULT_COLOR_SKIN,
            DEFAULT_COLOR_HAIR,
            DEFAULT_COLOR_EYE,
            0,
            0,
            0,
            DEFAULT_GENDER,
            List.of()
    );

    private boolean done;
    private int skinColor;
    private int hairColor;
    private int eyeColor;
    private int hair;
    private int oldHair;
    private int facial_hair;
    private String gender;
    private List<TattooLayer> tattoos;

    public IEditor(boolean done, int skinColor, int hairColor, int eyeColor,
                   int hair, int oldHair, int facial_hair, String gender,
                   List<TattooLayer> tattoos) {
        this.done       = done;
        this.skinColor  = skinColor;
        this.hairColor  = hairColor;
        this.eyeColor   = eyeColor;
        this.hair       = hair;
        this.oldHair    = oldHair;
        this.facial_hair = facial_hair;
        this.gender     = (gender != null && !gender.isEmpty()) ? gender : DEFAULT_GENDER;
        this.tattoos    = tattoos != null ? new ArrayList<>(tattoos) : new ArrayList<>();
    }

    public static final Codec<IEditor> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(
                    Codec.BOOL.fieldOf("done").forGetter(IEditor::isDone),
                    Codec.INT.fieldOf("skin_color").forGetter(IEditor::getSkinColor),
                    Codec.INT.fieldOf("hair_color").forGetter(IEditor::getHairColor),
                    Codec.INT.fieldOf("eye_color").forGetter(IEditor::getEyeColor),
                    Codec.INT.fieldOf("hair").forGetter(IEditor::getHair),
                    Codec.INT.fieldOf("old_hair").forGetter(IEditor::getOldHair),
                    Codec.INT.fieldOf("facial_hair").forGetter(IEditor::getFacialHair),
                    Codec.STRING.fieldOf("gender").forGetter(IEditor::getGender),
                    Codec.list(TattooLayer.CODEC).optionalFieldOf("tattoos", List.of())
                            .forGetter(IEditor::getTattoos)
            ).apply(instance, IEditor::new)
    );

    // Getters
    public boolean isDone()       { return done; }
    public int getSkinColor()     { return skinColor; }
    public int getHairColor()     { return hairColor; }
    public int getEyeColor()      { return eyeColor; }
    public int getHair()          { return hair; }
    public int getOldHair()       { return oldHair; }
    public int getFacialHair()    { return facial_hair; }
    public String getGender()     { return gender; }
    public boolean isFemale()     { return "female".equalsIgnoreCase(gender); }
    public boolean isMale()       { return "male".equalsIgnoreCase(gender); }
    public List<TattooLayer> getTattoos() { return tattoos; }

    // Withers
    public IEditor withDone(boolean done) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos);
    }
    public IEditor withSkinColor(int skinColor) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos);
    }
    public IEditor withHairColor(int hairColor) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos);
    }
    public IEditor withEyeColor(int eyeColor) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos);
    }
    public IEditor withHair(int hair) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos);
    }
    public IEditor withOldHair(int oldHair) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos);
    }
    public IEditor withFacialHair(int facial_hair) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos);
    }
    public IEditor withGender(String gender) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos);
    }
    public IEditor withTattoos(List<TattooLayer> tattoos) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos);
    }

    // Hex helpers
    public String getSkinColorHex() { return String.format("#%06X", skinColor & 0xFFFFFF); }
    public String getHairColorHex() { return String.format("#%06X", hairColor & 0xFFFFFF); }
    public String getEyeColorHex()  { return String.format("#%06X", eyeColor  & 0xFFFFFF); }
}
