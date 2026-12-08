package supersymmetry.api.warfare.simulation;

/**
 * Used to store all information regarding an object participating in a warfare simulation,
 * may or may not have events corresponding to it. A simulated object may have multiple events associated to it.
 * Events associated to an object are to be interpreted as being caused by said object
 */
public abstract class SimulatedObject {

    private static long nextID;
    private final long ID;

    public SimulatedObject() {
        ID = nextID++;
    }

    public long getID() {
        return ID;
    }
}
