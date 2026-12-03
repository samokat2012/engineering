package dev.e404.engineering.vehicle;

/** Movement behaviour of a vehicle type (airplane, truck, ship...). Register factories in EngineeringPlugin#controllers(). */
public interface VehicleController {
    void tick(VehicleInstance v, ControlInput in, long tick);
}
