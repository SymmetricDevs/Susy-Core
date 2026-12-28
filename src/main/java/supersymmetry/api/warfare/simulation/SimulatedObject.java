package supersymmetry.api.warfare.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.util.INBTSerializable;

import org.jspecify.annotations.Nullable;

import lombok.Getter;
import lombok.Setter;
import supersymmetry.api.warfare.ownership.IOwned;
import supersymmetry.api.warfare.ownership.Ownership;

/**
 * Used to store all information regarding an object participating in a warfare simulation,
 * may or may not have events corresponding to it. A simulated object may have multiple events associated to it.
 * Events associated to an object are to be interpreted as being caused by said object
 */
public abstract class SimulatedObject implements INBTSerializable<NBTTagCompound>, IOwned {

    /**
     * ID used by objects that have not been added to a simulation yet. IDs are allocated by the
     * owning {@link PlanetSimulation} when the object is registered, so that the simulation remains
     * the sole owner of its ID space.
     */
    public static final long UNASSIGNED_ID = -1L;

    static final String NBT_TYPE = "simObj";

    @Getter
    protected long ID;
    @Setter
    @Getter
    protected boolean isActive;
    protected Vec3d position;
    protected Ownership ownership = Ownership.NONE;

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
     * Allocates the object's ID. Called by {@link PlanetSimulation#addObject(SimulatedObject)}.
     */
    void assignID(long ID) {
        this.ID = ID;
    }

    public Vec3d getPos(long time) {
        return position;
    }

    public boolean shouldStayActive() {
        return false;
    }

    public int getCost() {
        return 1;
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

    public void readFromNBT(NBTTagCompound nbt) {
        this.ID = nbt.getLong("ID");
        this.isActive = nbt.getBoolean("isActive");
        this.position = new Vec3d(
                nbt.getDouble("posX"),
                nbt.getDouble("posY"),
                nbt.getDouble("posZ"));
        this.ownership = Ownership.readFromNBT(nbt, "Ownership");
    }

    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setString(NBT_TYPE, getType());
        nbt.setLong("ID", ID);
        nbt.setBoolean("isActive", isActive);
        nbt.setDouble("posX", position.x);
        nbt.setDouble("posY", position.y);
        nbt.setDouble("posZ", position.z);
        Ownership.writeToNBT(ownership, nbt, "Ownership");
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
