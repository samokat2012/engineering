package dev.e404.engineering.vehicle;

import dev.e404.engineering.core.VehicleType;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

final class TypeVec {
    private TypeVec() {}
    static Vector of(ConfigurationSection s, String key) { return VehicleType.vec(s.getList(key)); }
    static List<Vector> list(ConfigurationSection s, String key) {
        List<Vector> r = new ArrayList<>();
        for (Object o : s.getList(key, List.of())) r.add(VehicleType.vec(o));
        return r;
    }
}
