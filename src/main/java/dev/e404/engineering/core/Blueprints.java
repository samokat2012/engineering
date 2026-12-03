package dev.e404.engineering.core;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.util.*;

/** Categories and blueprints loaded from blueprints.yml. */
public final class Blueprints {
    public record Category(String id, String name, Material icon, List<String> description) {}
    public record Blueprint(String id, String category, String name, Material icon, List<String> description,
                            String resultKind, String resultId, int seconds, Map<Material, Integer> materials) {}

    public final Map<String, Category> categories = new LinkedHashMap<>();
    public final Map<String, Blueprint> blueprints = new LinkedHashMap<>();

    public void load(File file) {
        categories.clear();
        blueprints.clear();
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection cs = y.getConfigurationSection("categories");
        if (cs != null) for (String id : cs.getKeys(false)) {
            ConfigurationSection s = cs.getConfigurationSection(id);
            categories.put(id, new Category(id, s.getString("name", id), mat(s.getString("icon"), Material.PAPER), s.getStringList("description")));
        }
        ConfigurationSection bs = y.getConfigurationSection("blueprints");
        if (bs != null) for (String id : bs.getKeys(false)) {
            ConfigurationSection s = bs.getConfigurationSection(id);
            Map<Material, Integer> mats = new LinkedHashMap<>();
            ConfigurationSection ms = s.getConfigurationSection("materials");
            if (ms != null) for (String k : ms.getKeys(false)) {
                Material m = Material.matchMaterial(k);
                if (m == null) { System.err.println("[Engineering404] unknown material " + k + " in blueprint " + id); continue; }
                mats.put(m, Math.max(1, ms.getInt(k)));
            }
            String cat = s.getString("category", "");
            if (!categories.containsKey(cat)) { System.err.println("[Engineering404] blueprint " + id + ": unknown category " + cat); continue; }
            blueprints.put(id, new Blueprint(id, cat, s.getString("name", id), mat(s.getString("icon"), Material.PAPER),
                    s.getStringList("description"), s.getString("result.kind", "vehicle"), s.getString("result.id", id),
                    Math.max(1, s.getInt("time-seconds", 60)), mats));
        }
    }

    public List<Blueprint> in(String category) {
        List<Blueprint> l = new ArrayList<>();
        for (Blueprint b : blueprints.values()) if (b.category().equals(category)) l.add(b);
        return l;
    }

    private static Material mat(String s, Material def) {
        Material m = s == null ? null : Material.matchMaterial(s);
        return m == null ? def : m;
    }
}
