package dev.e404.engineering.core;

import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

public final class Keys {
    public static NamespacedKey KIND, ROOT, V_TYPE, V_OWNER, V_MODE, V_MEMBERS, V_FUEL, RECIPE_TABLE;
    private Keys() {}
    public static void init(Plugin p) {
        KIND = new NamespacedKey(p, "kind");
        ROOT = new NamespacedKey(p, "root");
        V_TYPE = new NamespacedKey(p, "vtype");
        V_OWNER = new NamespacedKey(p, "vowner");
        V_MODE = new NamespacedKey(p, "vmode");
        V_MEMBERS = new NamespacedKey(p, "vmembers");
        V_FUEL = new NamespacedKey(p, "vfuel");
        RECIPE_TABLE = new NamespacedKey(p, "construction_table");
    }
}
