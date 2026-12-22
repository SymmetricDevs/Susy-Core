package supersymmetry.api.warfare.simulation;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.nbt.NBTTagCompound;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.SusyLog;

/**
 * Registry and factory for reconstructing {@link SimulationEvent} subclasses from NBT.
 * <p>
 * The base {@link SimulationEvent} type is registered automatically. Additional event types
 * register themselves here by their stable {@link SimulationEvent#getType()} identifier.
 */
public final class SimulationEventFactory {

    private static final Map<String, Function<NBTTagCompound, SimulationEvent>> TYPES = new HashMap<>();

    static {
        register(SimulationEvent.DEFAULT_TYPE, SimulationEvent::new);
    }

    private SimulationEventFactory() {}

    /**
     * Registers the factory used to load a concrete event type.
     *
     * @param type
     *                stable type identifier returned by {@link SimulationEvent#getType()}
     * @param factory
     *                creates the event from its NBT. Common fields are restored afterwards by
     *                {@link SimulationEvent#readFromNBT(NBTTagCompound)}.
     */
    public static void register(String type, Function<NBTTagCompound, SimulationEvent> factory) {
        if (TYPES.put(type, factory) != null) {
            SusyLog.logger.warn("Replacing existing simulation event factory for type '{}'", type);
        }
    }

    /**
     * Reconstructs an event from NBT using its registered type factory.
     *
     * @param nbt
     *            the tag previously produced by {@link SimulationEvent#writeToNBT(NBTTagCompound)}
     * @return the loaded event, or {@code null} if its type is unknown
     */
    public static @Nullable SimulationEvent loadFromNBT(NBTTagCompound nbt) {
        String type = nbt.getString(SimulationEvent.NBT_TYPE);
        Function<NBTTagCompound, SimulationEvent> factory = TYPES.get(type);
        if (factory == null) {
            SusyLog.logger.error("Unknown simulation event type '{}', event will be skipped", type);
            return null;
        }
        SimulationEvent event = factory.apply(nbt);
        if (event != null) {
            event.readFromNBT(nbt);
        }
        return event;
    }
}
