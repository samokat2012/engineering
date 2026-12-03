package dev.e404.engineering.vehicle;

import dev.e404.engineering.EngineeringPlugin;
import dev.e404.engineering.core.*;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public final class VehicleManager {
    private final EngineeringPlugin plugin;
    private final Map<UUID, VehicleInstance> byRoot = new HashMap<>();
    private final Map<UUID, Boolean> bedrockCache = new HashMap<>();
    private final ControlAdapter javaAdapter = new ControlAdapter.Java();
    private ControlAdapter bedrockAdapter;
    private BukkitTask task;
    private long tick;

    public VehicleManager(EngineeringPlugin plugin) { this.plugin = plugin; }

    public void start() {
        bedrockAdapter = new ControlAdapter.Bedrock(plugin.getConfig().getBoolean("bedrock.look-pitch-climb", true),
                plugin.getConfig().getDouble("bedrock.pitch-deadzone", 12));
        for (World w : Bukkit.getWorlds())
            for (Interaction i : w.getEntitiesByClass(Interaction.class)) adopt(i);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::run, 1L, 1L);
    }

    public void shutdown() {
        if (task != null) task.cancel();
        for (VehicleInstance v : new ArrayList<>(byRoot.values())) { v.save(); v.despawn(); }
        byRoot.clear();
    }

    public void adopt(Interaction i) {
        if (byRoot.containsKey(i.getUniqueId())) return;
        String r = i.getPersistentDataContainer().get(Keys.ROOT, PersistentDataType.STRING);
        if (!"vehicle".equals(r)) return;
        VehicleData d = VehicleData.read(i.getPersistentDataContainer());
        VehicleType t = d.typeId == null ? null : plugin.vehicleTypes().get(d.typeId);
        if (t == null) return;
        byRoot.put(i.getUniqueId(), new VehicleInstance(plugin, t, d, i));
    }

    public void release(Interaction i) {
        VehicleInstance v = byRoot.remove(i.getUniqueId());
        if (v != null) { v.save(); v.despawn(); }
    }

    public void forget(VehicleInstance v) { byRoot.remove(v.root.getUniqueId()); }

    public VehicleInstance byRoot(Entity e) { return byRoot.get(e.getUniqueId()); }
    public VehicleInstance bySeat(Entity seat) {
        for (VehicleInstance v : byRoot.values()) if (v.isSeat(seat)) return v;
        return null;
    }
    public VehicleInstance ofPlayer(Player p) {
        if (p.getVehicle() != null) { VehicleInstance v = bySeat(p.getVehicle()); if (v != null) return v; }
        VehicleInstance best = null; double bd = 36;
        for (VehicleInstance v : byRoot.values()) {
            if (!v.world.equals(p.getWorld())) continue;
            double d = v.root.getLocation().distanceSquared(p.getLocation());
            if (d < bd) { bd = d; best = v; }
        }
        return best;
    }

    /** Spawns a new vehicle. The caller must already have consumed the item. */
    public VehicleInstance spawn(VehicleType t, VehicleData d, Location l) {
        Interaction root = l.getWorld().spawn(l, Interaction.class, e -> {
            e.setInteractionWidth((float) t.hitW);
            e.setInteractionHeight((float) t.hitH);
            e.setResponsive(true);
            e.setPersistent(true);
            d.write(e.getPersistentDataContainer());
            e.getPersistentDataContainer().set(Keys.ROOT, PersistentDataType.STRING, "vehicle");
        });
        VehicleInstance v = new VehicleInstance(plugin, t, d, root);
        byRoot.put(root.getUniqueId(), v);
        return v;
    }

    public boolean isBedrock(Player p) {
        return bedrockCache.computeIfAbsent(p.getUniqueId(), ControlAdapter::isBedrock);
    }
    public void forgetPlayer(UUID id) { bedrockCache.remove(id); }

    private void run() {
        tick++;
        for (VehicleInstance v : new ArrayList<>(byRoot.values())) {
            if (!v.valid()) { v.despawn(); byRoot.remove(v.root.getUniqueId()); continue; }
            if (!v.active()) continue;
            Player pilot = v.pilot();
            ControlAdapter ad = pilot != null && isBedrock(pilot) ? bedrockAdapter : javaAdapter;
            try {
                v.tick(tick, pilot != null && isBedrock(pilot), ad);
            } catch (Exception ex) {
                plugin.getLogger().warning("Vehicle tick error: " + ex);
            }
        }
    }
}
