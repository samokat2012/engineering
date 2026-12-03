package dev.e404.engineering.core;

/** How a 3D model is shown in the world. ARMOR_STAND = helmet slot (works with Geyser attachables). */
public enum Carrier {
    ARMOR_STAND, ITEM_DISPLAY;
    public static Carrier parse(String s) {
        try { return valueOf(s.toUpperCase()); } catch (Exception e) { return ARMOR_STAND; }
    }
}
