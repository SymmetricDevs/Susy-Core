package supersymmetry.api.warfare.simulation;

import supersymmetry.common.warfare.simulations.DebugSimulationEvent;
import supersymmetry.common.warfare.simulations.SimulatedTestTarget;

/**
 * Central registration point for concrete simulation object and event types.
 * <p>
 * The base {@link SimulationEvent} type registers itself in {@link SimulationEventFactory}.
 * Additional object and event types are registered here so that adding a type is a single line in
 * one place instead of a change in the simulation manager.
 * <p>
 * Registration is idempotent and must run before any simulation is loaded from disk.
 */
public final class SimulationTypes {

    private static boolean initialized;

    private SimulationTypes() {}

    /**
     * Registers every known simulation object and event type. Safe to call more than once.
     */
    public static synchronized void init() {
        if (initialized) {
            return;
        }
        initialized = true;

        SimulatedObjectFactory.register(SimulatedArtilleryShell.TYPE, SimulatedArtilleryShell::new);
        SimulatedObjectFactory.register(SimulatedTestTarget.TYPE, SimulatedTestTarget::new);
        SimulationEventFactory.register(DebugSimulationEvent.TYPE, DebugSimulationEvent::new);
    }
}
