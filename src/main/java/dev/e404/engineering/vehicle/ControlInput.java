package dev.e404.engineering.vehicle;

/** Platform independent pilot input. All values in [-1, 1]. */
public record ControlInput(float throttle, float turn, float climb) {
    public static final ControlInput NONE = new ControlInput(0, 0, 0);
}
