package supersymmetry.api.warfare.simulation;

import lombok.Getter;
import org.jspecify.annotations.NonNull;

/**
 * Represents events happening in the simulation (a missile hitting a target, or being intercepted etc...)
 * Each event has one associated object which is the one causing the event. But one event may affect multiple objects.
 * Each event must have a timestamp, which represents at what time it must be triggered and is used to sort events in a
 * PriorityQueue
 */
public class SimulationEvent implements Comparable<SimulationEvent> {

    @Getter
    private final long timestamp;
    @Getter
    private final long objectID;

    public SimulationEvent(long timestamp, long objectID) {
        this.timestamp = timestamp;
        this.objectID = objectID;
    }

    @Override
    public int compareTo(@NonNull SimulationEvent o) {
        return Long.compare(this.timestamp, o.timestamp);
    }

}
