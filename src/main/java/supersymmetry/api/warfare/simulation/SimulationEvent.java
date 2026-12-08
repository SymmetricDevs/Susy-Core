package supersymmetry.api.warfare.simulation;

import org.jspecify.annotations.NonNull;

/**
 * Represents events happening in the simulation (a missile hitting a target, or being intercepted etc...)
 * Each event has one associated object which is the one causing the event. But one event may affect multiple objects.
 */
public class SimulationEvent implements Comparable<SimulationEvent> {

    private final long endTime;
    private final long objectID;

    public SimulationEvent(long endTime, long objectID) {
        this.endTime = endTime;
        this.objectID = objectID;
    }

    @Override
    public int compareTo(@NonNull SimulationEvent o) {
        return Long.compare(this.endTime, o.endTime);
    }

    public long getObjectID() {
        return objectID;
    }

}
