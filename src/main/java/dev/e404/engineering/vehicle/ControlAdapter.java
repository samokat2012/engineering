package dev.e404.engineering.vehicle;

import org.bukkit.Input;
import org.bukkit.entity.Player;

import java.util.UUID;

/** Converts platform specific player input to ControlInput. */
public interface ControlAdapter {
    ControlInput read(Player p);

    /** Java: keys exactly as specified. W/S throttle, A/D turn, Space climb, Shift descend. */
    final class Java implements ControlAdapter {
        @Override public ControlInput read(Player p) {
            Input i = p.getCurrentInput();
            return new ControlInput((i.isForward() ? 1 : 0) - (i.isBackward() ? 1 : 0),
                    (i.isRight() ? 1 : 0) - (i.isLeft() ? 1 : 0),
                    (i.isJump() ? 1 : 0) - (i.isSneak() ? 1 : 0));
        }
    }

    /**
     * Bedrock (via Geyser/Floodgate). Touch / gamepad controls differ: the sneak button doubles as "dismount"
     * and a jump button may not be present, so optionally look pitch is used as climb/descend fallback.
     * MUST be verified on a real Bedrock client (see README).
     */
    final class Bedrock implements ControlAdapter {
        private final boolean lookClimb;
        private final double deadzone;
        public Bedrock(boolean lookClimb, double deadzone) { this.lookClimb = lookClimb; this.deadzone = deadzone; }
        @Override public ControlInput read(Player p) {
            Input i = p.getCurrentInput();
            float climb = (i.isJump() ? 1 : 0) - (i.isSneak() ? 1 : 0);
            if (climb == 0 && lookClimb) {
                float pitch = p.getLocation().getPitch();
                if (Math.abs(pitch) > deadzone) climb = (float) Math.max(-1, Math.min(1, -pitch / 35.0));
            }
            return new ControlInput((i.isForward() ? 1 : 0) - (i.isBackward() ? 1 : 0),
                    (i.isRight() ? 1 : 0) - (i.isLeft() ? 1 : 0), climb);
        }
    }

    static boolean isBedrock(UUID id) {
        if (id.getMostSignificantBits() == 0L) return true; // Floodgate UUID format
        try {
            Class<?> c = Class.forName("org.geysermc.floodgate.api.FloodgateApi");
            Object api = c.getMethod("getInstance").invoke(null);
            return (boolean) c.getMethod("isFloodgatePlayer", UUID.class).invoke(api, id);
        } catch (Throwable t) { return false; }
    }
}
