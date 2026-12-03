package dev.e404.engineering.workbench;

import dev.e404.engineering.EngineeringPlugin;
import dev.e404.engineering.core.*;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.*;

/** Registry of construction tables + persistent production jobs. Jobs only progress while the server runs. */
public final class WorkbenchManager {
    public static final class Job {
        public String blueprint;
        public UUID owner;
        public long elapsedMs, totalMs;
        public Map<Material, Integer> spent = new LinkedHashMap<>();
        boolean notified;
        public boolean done() { return elapsedMs >= totalMs; }
    }
    public static final class Workbench {
        public final String id;
        public final UUID owner;
        public final Location loc;
        public float yaw;
        public Job job;
        Interaction hit;
        Entity model;
        Workbench(String id, UUID owner, Location loc) { this.id = id; this.owner = owner; this.loc = loc; }
    }

    private final EngineeringPlugin plugin;
    private final Map<String, Workbench> byId = new LinkedHashMap<>();
    private final Map<String, Workbench> byBlock = new HashMap<>();
    private final File file;
    private BukkitTask task;
    private long last = System.currentTimeMillis();
    private int tickN;
    private boolean dirty;

    public WorkbenchManager(EngineeringPlugin plugin) {
        this.plugin = plugin;
        file = new File(plugin.getDataFolder(), "workbenches.yml");
    }

    private static String key(Location l) { return l.getWorld().getName() + ":" + l.getBlockX() + ":" + l.getBlockY() + ":" + l.getBlockZ(); }
    public Workbench at(Block b) { return byBlock.get(key(b.getLocation())); }
    public Workbench byEntity(Entity e) {
        String v = e.getPersistentDataContainer().get(Keys.ROOT, PersistentDataType.STRING);
        return v != null && v.startsWith("table:") ? byId.get(v.substring(6)) : null;
    }
    public Collection<Workbench> all() { return byId.values(); }
    public void markDirty() { dirty = true; }

    public int countOf(UUID owner) {
        int n = 0;
        for (Workbench w : byId.values()) if (w.owner.equals(owner)) n++;
        return n;
    }

    public Workbench place(Player p, Block b, float yaw) {
        Workbench w = new Workbench(UUID.randomUUID().toString(), p.getUniqueId(), b.getLocation());
        w.yaw = Math.round(yaw / 90f) * 90f;
        index(w);
        b.setType(baseBlock());
        ensure(w);
        save();
        return w;
    }

    private Material baseBlock() {
        Material m = Material.matchMaterial(plugin.getConfig().getString("workbench.base-block", "BARRIER"));
        return m == null ? Material.BARRIER : m;
    }

    private void index(Workbench w) { byId.put(w.id, w); byBlock.put(key(w.loc), w); }

    public void remove(Workbench w) {
        byId.remove(w.id);
        byBlock.remove(key(w.loc));
        despawn(w);
        if (w.loc.getBlock().getType() == baseBlock()) w.loc.getBlock().setType(Material.AIR);
        save();
    }

    // ---- entities ----
    private void despawn(Workbench w) {
        if (w.hit != null) w.hit.remove();
        if (w.model != null) w.model.remove();
        w.hit = null; w.model = null;
    }

    void ensure(Workbench w) {
        World world = w.loc.getWorld();
        if (world == null || !world.isChunkLoaded(w.loc.getBlockX() >> 4, w.loc.getBlockZ() >> 4)) return;
        if (w.loc.getBlock().getType() == Material.AIR) w.loc.getBlock().setType(baseBlock());
        Location base = w.loc.clone().add(0.5, 0, 0.5);
        if (w.hit == null || !w.hit.isValid()) {
            w.hit = world.spawn(base.clone().add(0, -0.025, 0), Interaction.class, e -> {
                e.setInteractionWidth(1.05f);
                e.setInteractionHeight(1.05f);
                e.setResponsive(true);
                e.setPersistent(false);
                e.getPersistentDataContainer().set(Keys.ROOT, PersistentDataType.STRING, "table:" + w.id);
            });
        }
        if (w.model == null || !w.model.isValid()) {
            Carrier c = Carrier.parse(plugin.getConfig().getString("workbench.carrier", "ARMOR_STAND"));
            Location center = base.clone().add(0, 1.75, 0);
            center.setYaw(w.yaw);
            w.model = ModelEntities.spawn(c, center, "eng404:construction_table");
            w.model.setRotation(w.yaw, 0);
        }
    }

    // ---- lifecycle ----
    public void start() {
        load();
        // clean up strays left by a crash
        for (World world : Bukkit.getWorlds())
            for (Interaction i : world.getEntitiesByClass(Interaction.class)) {
                String v = i.getPersistentDataContainer().get(Keys.ROOT, PersistentDataType.STRING);
                if (v != null && v.startsWith("table:")) i.remove();
            }
        for (Workbench w : byId.values()) ensure(w);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
    }

    public void shutdown() {
        if (task != null) task.cancel();
        save();
        for (Workbench w : byId.values()) despawn(w);
    }

    private void tick() {
        long now = System.currentTimeMillis();
        long dt = Math.max(0, Math.min(now - last, 5000));
        last = now;
        tickN++;
        for (Workbench w : byId.values()) {
            if (tickN % 5 == 0) ensure(w);
            Job j = w.job;
            if (j == null) continue;
            if (!j.done()) {
                j.elapsedMs += dt;
                dirty = true;
                World world = w.loc.getWorld();
                if (world != null && world.isChunkLoaded(w.loc.getBlockX() >> 4, w.loc.getBlockZ() >> 4)) {
                    Location c = w.loc.clone().add(0.5, 1.2, 0.5);
                    world.spawnParticle(Particle.CRIT, c, 2, 0.25, 0.2, 0.25, 0.01);
                    if (tickN % 4 == 0) world.playSound(c, "block.smithing_table.use", SoundCategory.BLOCKS, 0.4f, 1.1f);
                }
                if (j.done()) finish(w, j);
            } else if (!j.notified) finish(w, j);
        }
        if (dirty && tickN % 15 == 0) save();
    }

    private void finish(Workbench w, Job j) {
        j.notified = true;
        dirty = true;
        World world = w.loc.getWorld();
        if (world != null) {
            Location c = w.loc.clone().add(0.5, 1.3, 0.5);
            world.spawnParticle(Particle.HAPPY_VILLAGER, c, 12, 0.4, 0.3, 0.4, 0);
            world.playSound(c, "entity.player.levelup", SoundCategory.BLOCKS, 0.8f, 1.2f);
        }
        Player p = Bukkit.getPlayer(j.owner);
        if (p != null) p.sendMessage(Txt.c("&a[Стол конструкций] Сборка завершена! Заберите результат у стола."));
    }

    // ---- persistence ----
    private void load() {
        byId.clear(); byBlock.clear();
        if (!file.exists()) return;
        YamlConfiguration y = YamlConfiguration.loadConfiguration(file);
        ConfigurationSection s = y.getConfigurationSection("benches");
        if (s == null) return;
        for (String id : s.getKeys(false)) {
            ConfigurationSection b = s.getConfigurationSection(id);
            World world = Bukkit.getWorld(b.getString("world", ""));
            if (world == null) continue;
            Workbench w = new Workbench(id, UUID.fromString(b.getString("owner")),
                    new Location(world, b.getInt("x"), b.getInt("y"), b.getInt("z")));
            w.yaw = (float) b.getDouble("yaw");
            ConfigurationSection j = b.getConfigurationSection("job");
            if (j != null) {
                Job job = new Job();
                job.blueprint = j.getString("blueprint");
                job.owner = UUID.fromString(j.getString("owner"));
                job.elapsedMs = j.getLong("elapsed");
                job.totalMs = j.getLong("total");
                ConfigurationSection sp = j.getConfigurationSection("spent");
                if (sp != null) for (String m : sp.getKeys(false)) {
                    Material mat = Material.matchMaterial(m);
                    if (mat != null) job.spent.put(mat, sp.getInt(m));
                }
                w.job = job;
            }
            index(w);
        }
    }

    public synchronized void save() {
        dirty = false;
        YamlConfiguration y = new YamlConfiguration();
        for (Workbench w : byId.values()) {
            String p = "benches." + w.id + ".";
            y.set(p + "world", w.loc.getWorld().getName());
            y.set(p + "x", w.loc.getBlockX()); y.set(p + "y", w.loc.getBlockY()); y.set(p + "z", w.loc.getBlockZ());
            y.set(p + "owner", w.owner.toString());
            y.set(p + "yaw", w.yaw);
            if (w.job != null) {
                y.set(p + "job.blueprint", w.job.blueprint);
                y.set(p + "job.owner", w.job.owner.toString());
                y.set(p + "job.elapsed", w.job.elapsedMs);
                y.set(p + "job.total", w.job.totalMs);
                for (var e : w.job.spent.entrySet()) y.set(p + "job.spent." + e.getKey().name(), e.getValue());
            }
        }
        try {
            plugin.getDataFolder().mkdirs();
            File tmp = new File(file.getPath() + ".tmp");
            y.save(tmp);
            java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING, java.nio.file.StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException ex) {
            plugin.getLogger().severe("Cannot save workbenches.yml: " + ex.getMessage());
        }
    }
}
