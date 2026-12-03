package dev.e404.engineering.vehicle;

import dev.e404.engineering.core.Collisions;
import dev.e404.engineering.core.Txt;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

import dev.e404.engineering.core.VehicleType;

/** Free 3D flight: smooth acceleration, bank/pitch, stall, glide when the engine is off. */
public final class AirplaneController implements VehicleController {
    private final double maxSpeed, accel, brake, drag, glideDrag, reverseMax, takeoff, stall, turnRate,
            pitchMax, pitchRate, glidePitch, glideSink, maxRoll, crashSpeed, hw, h;

    public AirplaneController(VehicleType t) {
        ConfigurationSection c = t.physics;
        maxSpeed = c.getDouble("max-speed", 0.75);
        accel = c.getDouble("accel", 0.012);
        brake = c.getDouble("brake", 0.03);
        drag = c.getDouble("drag", 0.004);
        glideDrag = c.getDouble("glide-drag", 0.003);
        reverseMax = c.getDouble("reverse-max", 0.08);
        takeoff = c.getDouble("takeoff-speed", 0.35);
        stall = c.getDouble("stall-speed", 0.22);
        turnRate = c.getDouble("turn-rate", 3.2);
        pitchMax = c.getDouble("pitch-max", 38);
        pitchRate = c.getDouble("pitch-rate", 1.6);
        glidePitch = c.getDouble("glide-pitch", 9);
        glideSink = c.getDouble("glide-sink", 0.035);
        maxRoll = c.getDouble("max-roll", 28);
        crashSpeed = c.getDouble("crash-speed", 0.45);
        hw = t.colHW;
        h = t.colH;
    }

    @Override
    public void tick(VehicleInstance v, ControlInput in, long tick) {
        Player pilot = v.pilot();
        if (pilot == null) in = ControlInput.NONE;

        // ---- engine ----
        if (pilot == null && v.engineOn) v.setEngine(false);
        if (pilot != null && in.throttle() > 0 && v.data.fuel > 0 && !v.engineOn) v.setEngine(true);
        if (v.engineOn) {
            if (v.data.fuel <= 0) {
                v.setEngine(false);
                if (pilot != null) pilot.sendMessage(Txt.c("&cТопливо закончилось. Двигатель выключен — режим планирования."));
            } else v.burn(1.0 / 20.0);
        }
        // landed and idle -> engine off
        if (v.engineOn && v.grounded && Math.abs(v.speed) < 0.01 && in.throttle() <= 0) v.setEngine(false);
        boolean thrust = v.engineOn;

        // ---- speed ----
        double sp = v.speed;
        if (thrust) {
            if (in.throttle() > 0) sp += accel * Math.max(0.15, 1 - sp / maxSpeed);
            else if (in.throttle() < 0) sp -= brake;
            else sp -= drag;
        } else {
            sp -= (in.throttle() < 0 ? brake : glideDrag);
            sp += Math.sin(Math.toRadians(v.pitch)) * 0.010; // dive gains speed, climb loses it
        }
        double minSp = (v.grounded && in.throttle() < 0 && thrust) ? -reverseMax : 0;
        sp = Math.max(minSp, Math.min(maxSpeed, sp));
        if (v.grounded && in.throttle() >= 0 && sp < 0) sp = 0;
        v.speed = sp;

        // ---- pitch ----
        double target;
        if (v.grounded && sp < takeoff) target = 0;
        else {
            target = -in.climb() * pitchMax;
            if (in.climb() == 0) target = thrust ? 0 : glidePitch;
        }
        if (!v.grounded && sp < stall) target = Math.max(target, 28); // stall: nose drops
        v.pitch += (float) Math.max(-pitchRate, Math.min(pitchRate, target - v.pitch));

        // ---- yaw / roll ----
        double steer = Math.min(1.0, Math.abs(sp) / 0.2) * (sp < 0 ? -1 : 1);
        v.yaw += (float) (in.turn() * turnRate * steer);
        v.yaw = wrap(v.yaw);
        float rollTarget = (float) (in.turn() * maxRoll * (v.grounded ? 0 : 1));
        v.roll += (rollTarget - v.roll) * 0.12f;

        // ---- velocity ----
        double yawR = Math.toRadians(v.yaw), pitR = Math.toRadians(v.pitch);
        double dx = -Math.sin(yawR) * Math.cos(pitR) * sp;
        double dy = -Math.sin(pitR) * sp;
        double dz = Math.cos(yawR) * Math.cos(pitR) * sp;
        if (!v.grounded) {
            if (!thrust) dy -= glideSink;
            if (sp < stall) dy -= (stall - sp) / stall * 0.25;
        } else if (dy < 0) dy = 0;

        move(v, dx, dy, dz);

        // ---- effects ----
        v.effects(tick, thrust);
    }

    private void move(VehicleInstance v, double dx, double dy, double dz) {
        boolean blockedH = false;
        double[] r = step(v, dx, 0, 0); v.x += r[0]; if (r[1] > 0) blockedH = true;
        r = step(v, 0, 0, dz); v.z += r[0]; if (r[1] > 0) blockedH = true;
        r = step(v, 0, dy, 0); v.y += r[0];
        boolean downBlocked = dy < 0 && r[1] > 0;
        double impactV = -dy;
        v.grounded = downBlocked || Collisions.hit(v.world, new BoundingBox(v.x - hw, v.y - 0.12, v.z - hw, v.x + hw, v.y + 0.02, v.z + hw));
        if (blockedH && v.speed > crashSpeed) { v.crash(); }
        else if (blockedH) v.speed *= 0.5;
        if (downBlocked && impactV > 0.5) v.crash();
    }

    /** Moves along one axis as far as possible. returns {applied, blocked(1/0)}. */
    private double[] step(VehicleInstance v, double dx, double dy, double dz) {
        if (dx == 0 && dy == 0 && dz == 0) return new double[]{0, 0};
        double f = 1.0;
        for (int i = 0; i < 5; i++) {
            BoundingBox bb = Collisions.box(v.x + dx * f, v.y + dy * f, v.z + dz * f, hw, h);
            if (!Collisions.hit(v.world, bb)) {
                double applied = (dx != 0 ? dx : dy != 0 ? dy : dz) * f;
                return new double[]{applied, f < 1.0 ? 1 : 0};
            }
            f *= 0.5;
        }
        return new double[]{0, 1};
    }

    private static float wrap(float y) {
        while (y > 180) y -= 360;
        while (y < -180) y += 360;
        return y;
    }
}
