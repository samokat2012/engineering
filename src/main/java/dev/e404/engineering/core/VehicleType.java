package dev.e404.engineering.core;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.util.Vector;

import java.util.*;

/** Definition of a vehicle read from vehicles.yml. Behaviour is chosen by the "controller" id. */
public final class VehicleType {
    public record PartDef(String model, Vector offset, double lift, double pivotY, boolean spin) {}
    public record SeatDef(boolean pilot, Vector offset) {}

    public final String id, name, controller, itemModel;
    public final double yawOffset, hitW, hitH, colHW, colH, capacity;
    public final List<PartDef> parts = new ArrayList<>();
    public final List<SeatDef> seats = new ArrayList<>();
    public final List<Material> accepted = new ArrayList<>();
    public final ConfigurationSection physics, effects;

    public VehicleType(String id, ConfigurationSection s) {
        this.id = id;
        name = s.getString("name", id);
        controller = s.getString("controller", "airplane");
        itemModel = s.getString("item-model", "eng404:" + id);
        yawOffset = s.getDouble("model-yaw-offset", 0);
        hitW = s.getDouble("hitbox.width", 2.4);
        hitH = s.getDouble("hitbox.height", 1.8);
        colHW = s.getDouble("collision.half-width", 0.7);
        colH = s.getDouble("collision.height", 1.5);
        capacity = s.getDouble("fuel.capacity-seconds", 1024);
        for (String m : s.getStringList("fuel.accepted")) {
            Material mat = Material.matchMaterial(m);
            if (mat != null) accepted.add(mat);
        }
        for (Map<?, ?> m : s.getMapList("parts"))
            parts.add(new PartDef(String.valueOf(m.get("model")), vec(m.get("offset")), num(m.get("center-lift"), 1.75),
                    num(m.get("pivot-y"), 0), Boolean.TRUE.equals(m.get("spin"))));
        for (Map<?, ?> m : s.getMapList("seats"))
            seats.add(new SeatDef("PILOT".equalsIgnoreCase(String.valueOf(m.get("role"))), vec(m.get("offset"))));
        ConfigurationSection p = s.getConfigurationSection("physics");
        physics = p != null ? p : new MemoryConfiguration();
        ConfigurationSection e = s.getConfigurationSection("effects");
        effects = e != null ? e : new MemoryConfiguration();
    }

    public static Vector vec(Object o) {
        if (o instanceof List<?> l && l.size() >= 3)
            return new Vector(num(l.get(0), 0), num(l.get(1), 0), num(l.get(2), 0));
        return new Vector();
    }
    private static double num(Object o, double def) { return o instanceof Number n ? n.doubleValue() : def; }

    public double primaryFuelSeconds(Fuels f) {
        return accepted.isEmpty() ? 1 : Math.max(0.001, f.seconds(accepted.get(0)));
    }
}
