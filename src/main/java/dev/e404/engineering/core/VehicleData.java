package dev.e404.engineering.core;

import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/** Persistent state of a vehicle. Stored in the PDC of the root entity and of the vehicle item. */
public final class VehicleData {
    public enum Access { OWNER, TRUSTED, PUBLIC }
    public enum Right { PASSENGER, PILOT }

    public String typeId;
    public UUID owner;
    public Access mode = Access.TRUSTED;
    public final Map<UUID, Right> members = new LinkedHashMap<>();
    public double fuel; // seconds of engine work

    public Right rightOf(UUID p) {
        if (p.equals(owner)) return Right.PILOT;
        if (mode == Access.OWNER) return null;
        Right r = members.get(p);
        if (r == null && mode == Access.PUBLIC) return Right.PASSENGER;
        return r;
    }

    public void write(PersistentDataContainer c) {
        c.set(Keys.V_TYPE, PersistentDataType.STRING, typeId);
        if (owner != null) c.set(Keys.V_OWNER, PersistentDataType.STRING, owner.toString());
        c.set(Keys.V_MODE, PersistentDataType.STRING, mode.name());
        StringBuilder sb = new StringBuilder();
        for (var e : members.entrySet()) {
            if (sb.length() > 0) sb.append(',');
            sb.append(e.getKey()).append(':').append(e.getValue().name());
        }
        c.set(Keys.V_MEMBERS, PersistentDataType.STRING, sb.toString());
        c.set(Keys.V_FUEL, PersistentDataType.DOUBLE, fuel);
    }

    public static VehicleData read(PersistentDataContainer c) {
        VehicleData d = new VehicleData();
        d.typeId = c.get(Keys.V_TYPE, PersistentDataType.STRING);
        String o = c.get(Keys.V_OWNER, PersistentDataType.STRING);
        if (o != null) try { d.owner = UUID.fromString(o); } catch (Exception ignored) {}
        String m = c.get(Keys.V_MODE, PersistentDataType.STRING);
        if (m != null) try { d.mode = Access.valueOf(m); } catch (Exception ignored) {}
        String mem = c.get(Keys.V_MEMBERS, PersistentDataType.STRING);
        if (mem != null && !mem.isEmpty()) for (String s : mem.split(",")) {
            String[] p = s.split(":");
            try { d.members.put(UUID.fromString(p[0]), Right.valueOf(p[1])); } catch (Exception ignored) {}
        }
        Double f = c.get(Keys.V_FUEL, PersistentDataType.DOUBLE);
        d.fuel = f == null ? 0 : f;
        return d;
    }
}
