package supersymmetry.api.warfare.simulation;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.util.INBTSerializable;

/**
 * Used to store all information regarding an object participating in a warfare simulation,
 * may or may not have events corresponding to it. A simulated object may have multiple events associated to it.
 * Events associated to an object are to be interpreted as being caused by said object
 */
public abstract class SimulatedObject implements INBTSerializable<NBTTagCompound> {

    private static long nextID;

    @Getter
    protected final long ID;
    @Setter
    @Getter
    protected boolean isActive;
    protected Vec3d position;

    public SimulatedObject(Vec3d initialPosition) {
        ID = nextID++;
        this.isActive = true;
        this.position = initialPosition;
    }

    public SimulatedObject(double x, double y, double z) {
        this(new Vec3d(x, y, z));
    }

    public Vec3d getPos() {
        return position;
    }

    public boolean shouldStayActive() {
        return false;
    }

    public void runLogic() {

    }

    public void readFromNBT(NBTTagCompound nbt) {

    };

    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        return nbt;
    };

    public void deserializeNBT(NBTTagCompound nbt)
    {
        this.readFromNBT(nbt);
    }

    public NBTTagCompound serializeNBT()
    {
        return this.writeToNBT(new NBTTagCompound());
    }

}
