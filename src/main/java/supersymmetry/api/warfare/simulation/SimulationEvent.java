package supersymmetry.api.warfare.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.INBTSerializable;

import org.jspecify.annotations.NonNull;

import lombok.Getter;
import supersymmetry.Supersymmetry;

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
                nbt.getLong("objectID")
        );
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
