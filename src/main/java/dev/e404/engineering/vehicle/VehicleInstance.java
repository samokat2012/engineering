package dev.e404.engineering.vehicle;

import dev.e404.engineering.EngineeringPlugin;
import io.papermc.paper.entity.TeleportFlag;
import dev.e404.engineering.core.*;
import dev.e404.engineering.core.VehicleType.PartDef;
import dev.e404.engineering.core.VehicleType.SeatDef;
import dev.e404.engineering.gui.FuelGui;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.EulerAngle;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;

/** Runtime object of one vehicle. Persistent state lives in the PDC of the root Interaction entity. */
public final class VehicleInstance {
    private final EngineeringPlugin plugin;
    public final VehicleType type;
    public final VehicleData data;
    public final Interaction root;
    public final World world;
    public double x, y, z, speed;
    public float yaw, pitch, roll;
    public boolean engineOn, grounded = true, closing;
    private double propAngle;
    private final VehicleController controller;
    private final Carrier carrier;
    private final List<Entity> seats = new ArrayList<>();
    private final List<Entity> parts = new ArrayList<>();
    private boolean dirty;
    private FuelGui fuelGui;
    private int hudTick;

    public VehicleInstance(EngineeringPlugin plugin, VehicleType type, VehicleData data, Interaction root) {
        this.plugin = plugin; this.type = type; this.data = data; this.root = root;
        this.world = root.getWorld();
        Location l = root.getLocation();
        x = l.getX(); y = l.getY(); z = l.getZ(); yaw = l.getYaw();
        carrier = Carrier.parse(plugin.getConfig().getString("workbench.carrier", "ARMOR_STAND"));
        var f = plugin.controllers().get(type.controller);
        controller = f != null ? f.apply(type) : (v, in, t) -> {};
        spawnChildren();
    }

    public boolean valid() { return root.isValid(); }
    public List<Entity> seats() { return seats; }

    // ---------- entities ----------
    private void spawnChildren() {
        for (SeatDef sd : type.seats) {
            Location l = at(sd.offset());
            ArmorStand s = world.spawn(l, ArmorStand.class, a -> {
                a.setInvisible(true); a.setMarker(true); a.setGravity(false); a.setSilent(true);
                a.setInvulnerable(true); a.setPersistent(false); a.setBasePlate(false);
            });
            seats.add(s);
        }
        for (PartDef pd : type.parts) {
            Location c = at(pd.offset()).add(up().multiply(pd.lift()));
            parts.add(ModelEntities.spawn(carrier, c, pd.model()));
        }
        sync();
    }

    public void despawn() {
        closing = true;
        for (Entity s : seats) { s.eject(); s.remove(); }
        for (Entity p : parts) p.remove();
        seats.clear(); parts.clear();
    }

    /** Remove the whole vehicle (root included). */
    public void destroy() { despawn(); root.remove(); }

    // ---------- geometry ----------
    private Vector fwd() {
        double sy = Math.sin(Math.toRadians(yaw)), cy = Math.cos(Math.toRadians(yaw));
        double sp = Math.sin(Math.toRadians(pitch)), cp = Math.cos(Math.toRadians(pitch));
        return new Vector(-sy * cp, -sp, cy * cp);
    }
    private Vector right() { double r = Math.toRadians(yaw); return new Vector(-Math.cos(r), 0, -Math.sin(r)); }
    private Vector up() {
        double sy = Math.sin(Math.toRadians(yaw)), cy = Math.cos(Math.toRadians(yaw));
        double sp = Math.sin(Math.toRadians(pitch)), cp = Math.cos(Math.toRadians(pitch));
        return new Vector(-sy * sp, cp, cy * sp);
    }
    /** Model space offset [right, up, back] -> world location. */
    public Location at(Vector o) {
        Vector v = right().multiply(o.getX()).add(up().multiply(o.getY())).add(fwd().multiply(-o.getZ()));
        return new Location(world, x + v.getX(), y + v.getY(), z + v.getZ(), yaw, 0);
    }

    // ---------- tick ----------
    public boolean active() { return pilot() != null || !grounded || Math.abs(speed) > 0.001 || engineOn; }

    public Player pilot() {
        for (int i = 0; i < seats.size() && i < type.seats.size(); i++)
            if (type.seats.get(i).pilot())
                for (Entity e : seats.get(i).getPassengers()) if (e instanceof Player p) return p;
        return null;
    }

    public void tick(long tick, boolean bedrockPilot, ControlAdapter adapter) {
        Player pilot = pilot();
        ControlInput in = pilot == null ? ControlInput.NONE : adapter.read(pilot); // passengers are never read
        controller.tick(this, in, tick);
        sync();
        if (++hudTick % 4 == 0) hud();
        if (fuelGui != null && tick % 20 == 0 && !fuelGui.getInventory().getViewers().isEmpty()) fuelGui.refresh();
        if (dirty && tick % 100 == 0) save();
    }

    public void sync() {
        Location base = new Location(world, x, y, z, yaw, 0);
        root.teleport(base);
        for (int i = 0; i < seats.size(); i++)
            seats.get(i).teleport(at(type.seats.get(i).offset()), TeleportFlag.EntityState.RETAIN_PASSENGERS);
        double spinRate = engineOn ? 45 + speed * 40 : 0;
        propAngle = (propAngle + spinRate) % 360;
        for (int i = 0; i < parts.size(); i++) {
            PartDef pd = type.parts.get(i);
            Entity e = parts.get(i);
            if (!e.isValid()) continue;
            float vis = (float) (-roll + (pd.spin() ? propAngle : 0)); // degrees around the model's forward axis
            Location anchor = at(pd.offset());
            float modelYaw = (float) (yaw + type.yawOffset);
            if (e instanceof ArmorStand st) {
                Location l = anchor.clone().add(0, pd.lift() - 1.75, 0);
                l.setYaw(modelYaw);
                st.teleport(l);
                st.setHeadPose(new EulerAngle(Math.toRadians(pitch), 0, Math.toRadians(vis)));
            } else if (e instanceof ItemDisplay d) {
                Location c = anchor.clone().add(up().multiply(pd.lift()));
                c.setYaw(modelYaw); c.setPitch(pitch);
                d.teleport(c);
                Quaternionf rot = new Quaternionf().rotateZ((float) Math.toRadians(vis));
                Vector3f pivot = new Vector3f(0, (float) (pd.pivotY() - pd.lift()), 0);
                Vector3f tr = new Vector3f(pivot).sub(rot.transform(new Vector3f(pivot)));
                d.setTransformation(new Transformation(tr, rot, new Vector3f(1, 1, 1), new Quaternionf()));
                d.setInterpolationDelay(0);
                d.setInterpolationDuration(1);
            }
        }
    }

    private void hud() {
        double cap = type.capacity;
        String bar = Txt.bar(data.fuel / cap, 20);
        String s = "&6Топливо " + bar + " &f" + (int) data.fuel + "с &8| &6Скорость &f" + String.format("%.1f", speed * 20)
                + " б/с &8| " + (engineOn ? "&aДвигатель ВКЛ" : "&cДвигатель ВЫКЛ");
        Player pilot = pilot();
        for (Entity seat : seats) for (Entity e : seat.getPassengers())
            if (e instanceof Player p) p.sendActionBar(Txt.c(e == pilot ? s : "&6Топливо &f" + (int) data.fuel + "с"));
    }

    // ---------- engine / fuel / effects ----------
    public void setEngine(boolean on) {
        if (on == engineOn) return;
        engineOn = on;
        String key = type.effects.getString(on ? "sound-start" : "sound-stop", on ? "block.beacon.activate" : "block.beacon.deactivate");
        world.playSound(new Location(world, x, y + 1, z), key, SoundCategory.NEUTRAL, 0.8f, on ? 1.6f : 1.2f);
    }

    public void burn(double seconds) { data.fuel = Math.max(0, data.fuel - seconds); dirty = true; }

    /** Adds fuel, returns how many seconds were really added (capacity respected). */
    public double addFuelSeconds(double s) {
        double add = Math.max(0, Math.min(s, type.capacity - data.fuel));
        data.fuel += add; dirty = true;
        return add;
    }
    public double removeFuelSeconds(double s) { double r = Math.min(s, data.fuel); data.fuel -= r; dirty = true; return r; }

    public void effects(long tick, boolean thrust) {
        if (!thrust) return;
        Location nose = at(TypeVec.of(type.effects, "smoke-offset"));
        if (tick % 3 == 0) world.spawnParticle(Particle.SMOKE, nose, 1, 0.05, 0.05, 0.05, 0.01);
        if (tick % 10 == 0)
            world.playSound(nose, type.effects.getString("sound-loop", "entity.bee.loop_aggressive"), SoundCategory.NEUTRAL, 0.35f, 0.6f);
        if (speed > 0.5 && !grounded && tick % 4 == 0)
            for (Vector w : TypeVec.list(type.effects, "wing-offsets"))
                world.spawnParticle(Particle.CLOUD, at(w), 1, 0, 0, 0, 0);
    }

    public void crash() {
        speed *= 0.25;
        world.playSound(new Location(world, x, y, z), "entity.generic.explode", SoundCategory.NEUTRAL, 0.5f, 1.6f);
        world.spawnParticle(Particle.POOF, x, y + 0.8, z, 8, 0.5, 0.3, 0.5, 0.02);
    }

    // ---------- gui / persistence ----------
    public FuelGui fuelGui(EngineeringPlugin pl) {
        if (fuelGui == null) fuelGui = new FuelGui(pl, this);
        return fuelGui;
    }
    public void markDirty() { dirty = true; }

    public void save() {
        dirty = false;
        data.write(root.getPersistentDataContainer());
        root.getPersistentDataContainer().set(Keys.ROOT, PersistentDataType.STRING, "vehicle");
    }

    public boolean isSeat(Entity e) { return seats.contains(e); }
}
