package supersymmetry.api.warfare.machines;

import net.minecraft.util.math.Vec3d;

import supersymmetry.api.warfare.sensors.SensorProfile;

/**
 * Server-side sensor contract for objects that can query a simulation for detected targets.
 * <p>
 * Implementations own when they scan and call
 * {@link supersymmetry.api.warfare.simulation.PlanetSimulation#scanSensor(ISensor)} on their own
 * server tick when active. The simulation still owns detection geometry, range rules, signatures
 * and channel filtering; sensors only provide their position/profile/lifecycle and consume the
 * returned list of detections.
 */
public interface ISensor {

    /**
     * Returns the current position of the sensor in blocks.
     */
    Vec3d getSensorPosition();

    /**
     * Returns the sensor's current detection profile. May be empty when no channel is active.
     */
    SensorProfile getSensorProfile();

    /**
     * Returns how many server ticks the sensor waits between scans. Informational for inspection;
     * the sensor itself is responsible for honoring this cadence.
     */
    default long getScanIntervalTicks() {
        return 10L;
    }

    /**
     * Returns the next global tick at which this sensor expects to scan, or {@code -1} when it does
     * not expose a schedule. Informational for inspection; the simulation does not schedule scans.
     */
    default long getNextScanTick() {
        return -1L;
    }

    /**
     * Returns whether the sensor is still valid. Sensors should check this before querying the
     * simulation.
     */
    default boolean isSensorValid() {
        return true;
    }
}
