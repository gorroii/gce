package org.gradezk.gce.AttachmentData;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import org.gradezk.gce.Utils.ColorUtils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
            List.of(),
            Map.of()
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

    /**
     * Free-form extensions supplied by content mods (races, backgrounds, …).
     * Keeping this generic means GCE does not need to know about those concepts
     * while still persisting and syncing them with the rest of the sheet.
     */
    private final Map<String, String> traits;

    public IEditor(boolean done, int skinColor, int hairColor, int eyeColor,
                   int hair, int oldHair, int facial_hair, String gender,
                   List<TattooLayer> tattoos, Map<String, String> traits) {
        this.done       = done;
        this.skinColor  = skinColor;
        this.hairColor  = hairColor;
        this.eyeColor   = eyeColor;
        this.hair       = hair;
        this.oldHair    = oldHair;
        this.facial_hair = facial_hair;
        this.gender     = (gender != null && !gender.isEmpty()) ? gender : DEFAULT_GENDER;
        this.tattoos    = tattoos != null ? new ArrayList<>(tattoos) : new ArrayList<>();
        this.traits     = traits != null ? Map.copyOf(traits) : Map.of();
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
                            .forGetter(IEditor::getTattoos),
                    Codec.unboundedMap(Codec.STRING, Codec.STRING).optionalFieldOf("traits", Map.of())
                            .forGetter(IEditor::getTraits)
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
    public Map<String, String> getTraits() { return traits; }

    public String getTrait(String key, String fallback) {
        return traits.getOrDefault(key, fallback);
    }

    // Withers
    public IEditor withDone(boolean done) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, traits);
    }
    public IEditor withSkinColor(int skinColor) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, traits);
    }
    public IEditor withHairColor(int hairColor) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, traits);
    }
    public IEditor withEyeColor(int eyeColor) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, traits);
    }
    public IEditor withHair(int hair) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, traits);
    }
    public IEditor withOldHair(int oldHair) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, traits);
    }
    public IEditor withFacialHair(int facial_hair) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, traits);
    }
    public IEditor withGender(String gender) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, traits);
    }
    public IEditor withTattoos(List<TattooLayer> tattoos) {
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, traits);
    }
    public IEditor withTrait(String key, String value) {
        Map<String, String> next = new HashMap<>(traits);
        if (value == null) {
            next.remove(key);
        } else {
            next.put(key, value);
        }
        return new IEditor(done, skinColor, hairColor, eyeColor, hair, oldHair, facial_hair, gender, tattoos, next);
    }

    // Hex helpers
    public String getSkinColorHex() { return ColorUtils.hex(skinColor); }
    public String getHairColorHex() { return ColorUtils.hex(hairColor); }
    public String getEyeColorHex()  { return ColorUtils.hex(eyeColor); }
}
