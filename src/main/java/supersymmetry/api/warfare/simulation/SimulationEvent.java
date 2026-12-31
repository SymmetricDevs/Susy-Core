package supersymmetry.api.warfare.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.INBTSerializable;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import lombok.Getter;
import supersymmetry.Supersymmetry;
import supersymmetry.api.SusyLog;

/**
 * Represents events happening in the simulation (a missile hitting a target, or being intercepted etc...)
 * Each event has one associated object which is the one causing the event. But one event may affect multiple objects.
 * Each event must have a timestamp, which represents at what time it must be triggered and is used to sort events in a
 * PriorityQueue
 */
public class SimulationEvent implements Comparable<SimulationEvent>, INBTSerializable<NBTTagCompound> {

    public static final String DEFAULT_TYPE = Supersymmetry.MODID + ":simulation_event";

    static final String NBT_TYPE = "simEvt";

    @Getter
    private long timestamp;
    @Getter
    private long objectID;

    public SimulationEvent(long timestamp, long objectID) {
        this.timestamp = timestamp;
        this.objectID = objectID;
    }

    public SimulationEvent(NBTTagCompound nbt) {
        this(
                nbt.getLong("timestamp"),
                nbt.getLong("objectID"));
    }

    /**
     * Constructor used by event factories while loading.
     */
    protected SimulationEvent() {
        this(0L, SimulatedObject.UNASSIGNED_ID);
    }

    /**
     * Stable type identifier used as the NBT discriminator. Subclasses must override this and
     * register a matching factory with
     * {@link SimulationEventFactory#register(String, java.util.function.Function)}.
     */
    public String getType() {
        return DEFAULT_TYPE;
    }

    @Override
    public int compareTo(@NonNull SimulationEvent o) {
        return Long.compare(this.timestamp, o.timestamp);
    }

    /**
     * Returns the tick budget cost of processing this event. By default, this is the causing
     * object's cost, or {@code 1} when the causing object is no longer present. Subclasses can
     * override this to account for heavier event work.
     */
    public int getCost(PlanetSimulation simulation) {
        SimulatedObject object = simulation.getObject(objectID);
        return object == null ? 1 : Math.max(0, object.getCost());
    }

    /**
     * Executes this event at its scheduled time. The default implementation preserves the
     * historical causing-object model: resolve {@link #getObjectID()}, discard it if missing,
     * remove it if inactive, otherwise call {@link SimulatedObject#runLogic(World, SimulationEvent)}
     * and remove the object if it should no longer stay active.
     * <p>
     * Subclasses can override this to resolve arbitrary target IDs or perform effects that are not
     * naturally caused by one persistent object. Any referenced object that has since been removed
     * should be treated as a stale event and ignored.
     *
     * @param simulation simulation processing this event
     * @param world      world attached to the simulation, or {@code null} if unavailable
     */
    public void dispatch(PlanetSimulation simulation, @Nullable World world) {
        SimulatedObject object = simulation.getObject(objectID);
        if (object == null) {
            SusyLog.logger.warn("Discarding simulation event for missing object {}", objectID);
            return;
        }
        if (!object.isActive()) {
            simulation.removeObject(object.getID());
            return;
        }
        object.runLogic(world, this);
        if (!object.shouldStayActive()) {
            simulation.removeObject(object.getID());
        }
    }

    public void readFromNBT(NBTTagCompound nbt) {
        this.timestamp = nbt.getLong("timestamp");
        this.objectID = nbt.getLong("objectID");
    }

    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setString(NBT_TYPE, getType());
        nbt.setLong("timestamp", timestamp);
        nbt.setLong("objectID", objectID);
        return nbt;
    }

    @Override
    public void deserializeNBT(NBTTagCompound nbt) {
        this.readFromNBT(nbt);
    }

    @Override
    public NBTTagCompound serializeNBT() {
        return this.writeToNBT(new NBTTagCompound());
    }
}
