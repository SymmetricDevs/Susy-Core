package supersymmetry.api.warfare.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.INBTSerializable;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import lombok.Getter;
import lombok.Setter;
import supersymmetry.api.warfare.ownership.IOwned;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.api.warfare.sensors.DetectionSignature;

/**
 * Used to store all information regarding an object participating in a warfare simulation,
 * may or may not have events corresponding to it. A simulated object may have multiple events associated to it.
 * Events associated to an object are to be interpreted as being caused by said object
 */
public abstract class SimulatedObject implements INBTSerializable<NBTTagCompound>, IOwned {

    /**
     * Default interception vulnerability factor returned by {@link #getInterceptability(String)}.
     */
    public static final float DEFAULT_INTERCEPTABILITY = 1.0F;

    /**
     * ID used by objects that have not been added to a simulation yet. IDs are allocated by the
     * owning {@link PlanetSimulation} when the object is registered, so that the simulation remains
     * the sole owner of its ID space.
     */
    public static final long UNASSIGNED_ID = -1L;

    static final String NBT_TYPE = "simObj";
    private static final String NBT_DETECTION_SIGNATURE = "DetectionSignature";

    @Getter
    protected long ID;
    @Setter
    @Getter
    protected boolean isActive;
    protected Vec3d position;
    protected Ownership ownership = Ownership.NONE;
    private DetectionSignature detectionSignature = DetectionSignature.empty();

    public SimulatedObject(Ownership ownership, Vec3d initialPosition) {
        this(ownership, UNASSIGNED_ID, initialPosition, true);
    }

    public SimulatedObject(Ownership ownership, double x, double y, double z) {
        this(ownership, new Vec3d(x, y, z));
    }

    public SimulatedObject(NBTTagCompound nbt) {
        this(
                Ownership.readFromNBT(nbt, "Ownership"),
                nbt.getLong("ID"),
                new Vec3d(
                        nbt.getDouble("posX"),
                        nbt.getDouble("posY"),
                        nbt.getDouble("posZ")),
                nbt.getBoolean("isActive"));
    }

    /**
     * Constructor intended for object factories when loading an object from NBT. The exact ID is
     * restored by {@link #readFromNBT(NBTTagCompound)}.
     */
    protected SimulatedObject(@Nullable Ownership ownership, long ID, Vec3d position, boolean isActive) {
        this.ownership = ownership == null ? Ownership.NONE : ownership;
        this.ID = ID;
        this.position = position;
        this.isActive = isActive;
    }

    @Override
    public Ownership getOwnership() {
        return ownership;
    }

    /**
     * Stable type identifier used as the NBT discriminator. Every concrete subclass must return a
     * unique value and register a matching factory with
     * {@link SimulatedObjectFactory#register(String, java.util.function.Function)}.
     */
    public abstract String getType();

    /**
     * Called once after the object has been assigned an ID and added to a
     * {@link PlanetSimulation} through {@link PlanetSimulation#addObject(SimulatedObject)}. Use
     * this hook to initialize derived data from properties supplied before spawning, such as
     * computing a detection signature. It is not called when objects are restored from NBT; their
     * persisted state is restored by {@link #readFromNBT(NBTTagCompound)} instead.
     */
    public void onCreation() {}

    /**
     * Allocates the object's ID. Called by {@link PlanetSimulation#addObject(SimulatedObject)}.
     */
    void assignID(long ID) {
        this.ID = ID;
    }

    public Vec3d getPos(long time) {
        return position;
    }

    /**
     * Returns how this object appears to warfare sensors. The signature is cached on this object so
     * scans do not need to rebuild it; subclasses set it in {@link #onCreation()} or whenever their
     * detectability changes through {@link #setDetectionSignature(DetectionSignature)}.
     *
     * @return the object's detection signature, never null
     */
    public final DetectionSignature getDetectionSignature() {
        return detectionSignature;
    }

    /**
     * Replaces this object's cached detection signature. {@code null} is treated as
     * {@link DetectionSignature#empty()}.
     *
     * @param detectionSignature
     *                           the new signature, or {@code null} for none
     */
    protected final void setDetectionSignature(@Nullable DetectionSignature detectionSignature) {
        this.detectionSignature = detectionSignature == null ? DetectionSignature.empty() : detectionSignature;
    }

    public boolean shouldStayActive() {
        return false;
    }

    public int getCost() {
        return 1;
    }

    /**
     * Returns this object's vulnerability to the given interceptor type or modality as a scalar
     * factor used by interception probability calculations. {@code 0} means immune and
     * {@link #DEFAULT_INTERCEPTABILITY} is the baseline; subclasses can override this to model
     * resistance such as hardened shells or stealthy vehicles.
     *
     * @param interceptorTypeId
     *                          stable identifier of the interceptor type or modality
     * @return non-negative interceptability factor
     */
    public float getInterceptability(@NonNull String interceptorTypeId) {
        return DEFAULT_INTERCEPTABILITY;
    }

    /**
     * Method to override to have the objects run their logic when triggered by the associated event.
     * 
     * @param worldIn
     *                World to affect
     * @param event
     *                Simulation event that triggered the object
     */
    public void runLogic(World worldIn, SimulationEvent event) {}

    /**
     * Called once after this object has been removed by gameplay destruction or interception, not by
     * normal event expiry or silent cleanup. Use for one-shot world effects or sound. Pending
     * events referencing this object become stale and are ignored automatically.
     *
     * @param simulation
     *                    simulation that owned the object
     * @param world
     *                    world where destruction occurred, or {@code null} if unavailable
     * @param sourceEvent
     *                    event that caused the destruction, or {@code null} for manual destruction
     */
    public void onDestroyed(PlanetSimulation simulation, @Nullable World world,
                            @Nullable SimulationEvent sourceEvent) {}

    public void readFromNBT(NBTTagCompound nbt) {
        this.ID = nbt.getLong("ID");
        this.isActive = nbt.getBoolean("isActive");
        this.position = new Vec3d(
                nbt.getDouble("posX"),
                nbt.getDouble("posY"),
                nbt.getDouble("posZ"));
        this.ownership = Ownership.readFromNBT(nbt, "Ownership");
        if (nbt.hasKey(NBT_DETECTION_SIGNATURE, Constants.NBT.TAG_LIST)) {
            this.detectionSignature = DetectionSignature.readFromNBT(nbt, NBT_DETECTION_SIGNATURE);
        } else {
            this.detectionSignature = DetectionSignature.empty();
        }
    }

    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setString(NBT_TYPE, getType());
        nbt.setLong("ID", ID);
        nbt.setBoolean("isActive", isActive);
        nbt.setDouble("posX", position.x);
        nbt.setDouble("posY", position.y);
        nbt.setDouble("posZ", position.z);
        Ownership.writeToNBT(ownership, nbt, "Ownership");
        detectionSignature.writeToNBT(nbt, NBT_DETECTION_SIGNATURE);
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
