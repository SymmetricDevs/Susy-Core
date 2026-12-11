package supersymmetry.api.warfare.simulation;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.nbt.NBTTagCompound;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.SusyLog;

/**
 * Registry and factory for reconstructing {@link SimulatedObject} subclasses from NBT.
 * <p>
 * Concrete object types register themselves here by their stable {@link SimulatedObject#getType()}
 * identifier. This keeps the load logic out of the object class and makes adding new object types a
 * single registration call.
 */
public final class SimulatedObjectFactory {

    private static final Map<String, Function<NBTTagCompound, SimulatedObject>> TYPES = new HashMap<>();

    private SimulatedObjectFactory() {}

    /**
     * Registers the factory used to load a concrete simulated object type.
     *
     * @param type
     *                stable type identifier returned by {@link SimulatedObject#getType()}
     * @param factory
     *                creates the object from its NBT. The object's base fields are restored afterwards
     *                by {@link SimulatedObject#readFromNBT(NBTTagCompound)}.
     */
    public static void register(String type, Function<NBTTagCompound, SimulatedObject> factory) {
        if (TYPES.put(type, factory) != null) {
            SusyLog.logger.warn("Replacing existing simulated object factory for type '{}'", type);
        }
    }

    /**
     * Reconstructs a simulated object from NBT using its registered type factory.
     *
     * @param nbt
     *            the tag previously produced by
     *            {@link SimulatedObject#writeToNBT(NBTTagCompound)}
     * @return the loaded object, or {@code null} if its type is unknown
     */
    public static @Nullable SimulatedObject loadFromNBT(NBTTagCompound nbt) {
        String type = nbt.getString(SimulatedObject.NBT_TYPE);
        Function<NBTTagCompound, SimulatedObject> factory = TYPES.get(type);
        if (factory == null) {
            SusyLog.logger.error("Unknown simulated object type '{}', object will be skipped", type);
            return null;
        }
        SimulatedObject object = factory.apply(nbt);
        if (object != null) {
            object.readFromNBT(nbt);
        }
        return object;
    }
}
