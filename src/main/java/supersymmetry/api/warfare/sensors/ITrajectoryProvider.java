package supersymmetry.api.warfare.sensors;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.warfare.simulation.trajectory.ITrajectory;

/**
 * Implemented by simulated objects that travel along a known {@link ITrajectory}.
 * <p>
 * Exposing the trajectory lets sensors, mainframes and counter-battery systems query future
 * positions, launch origins and flight times without depending on concrete object classes.
 */
public interface ITrajectoryProvider {

    /**
     * Returns the object's trajectory, or {@code null} if it is not currently defined.
     */
    @Nullable ITrajectory getTrajectory();
}
