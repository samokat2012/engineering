package dev.e404.engineering.core;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

import java.util.HashMap;
import java.util.Map;

/** Fuel item -> seconds of engine work. */
public final class Fuels {
    private final Map<Material, Double> seconds = new HashMap<>();
    public void load(ConfigurationSection s) {
        seconds.clear();
        if (s == null) return;
        for (String k : s.getKeys(false)) {
            Material m = Material.matchMaterial(k);
            if (m != null && s.getDouble(k) > 0) seconds.put(m, s.getDouble(k));
        }
    }
    public double seconds(Material m) { return seconds.getOrDefault(m, 0.0); }
}
