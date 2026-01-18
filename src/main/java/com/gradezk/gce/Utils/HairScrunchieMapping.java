package com.gradezk.gce.Utils;

import java.util.HashMap;
import java.util.Map;

public class HairScrunchieMapping {
    private static final Map<Integer, Integer> HAIR_TO_SCRUNCHIE_MAP = new HashMap<>();
    
    static {
        // Define mappings: base hair type -> scrunchie hair type
        HAIR_TO_SCRUNCHIE_MAP.put(2, 7);  // Base hair 0 -> Scrunchie hair 10
  // Base hair 3 -> Scrunchie hair 13
        // Add more mappings as needed
    }
    
    /**
     * Gets the scrunchie hair type for a given base hair type
     * @param baseHairType The current hair type
     * @return The scrunchie hair type, or null if no mapping exists
     */
    public static Integer getScrunchieHair(int baseHairType) {
        return HAIR_TO_SCRUNCHIE_MAP.get(baseHairType);
    }
    
    /**
     * Checks if a hair type has a scrunchie variant
     */
    public static boolean hasScrunchieVariant(int baseHairType) {
        return HAIR_TO_SCRUNCHIE_MAP.containsKey(baseHairType);
    }
}