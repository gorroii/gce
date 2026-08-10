package org.gradezk.gce.AttachmentData;

public enum GCEClothesSlot {
    HEAD("head", 0),
    SHIRT("shirt", 1),
    PANTS("pants", 2),
    SHOES("shoes", 3),
    BRA("bra", 4),
    JACKET("jacket", 5),
    GLOVES("gloves", 6),
    PANTIES("panties", 7),
    BELT("belt", 8);

    private final String name;
    private final int id;

    GCEClothesSlot(String name, int id) {
        this.name = name;
        this.id = id;
    }

    public String getSerializedName() {
        return this.name;
    }

    public int getId() {
        return id;
    }

    public static GCEClothesSlot getFromID(int id) {
        for (GCEClothesSlot slot : values()) {
            if (slot.id == id) return slot;
        }
        throw new IllegalArgumentException("Invalid clothing slot ID: " + id);
    }

    public boolean isGenderSpecific() {
        return this == SHIRT || this == JACKET || this == GLOVES;
    }
}