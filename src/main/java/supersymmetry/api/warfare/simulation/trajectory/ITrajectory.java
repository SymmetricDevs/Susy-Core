package supersymmetry.api.warfare.simulation.trajectory;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.util.INBTSerializable;

public interface ITrajectory extends INBTSerializable<NBTTagCompound> {

    public Vec3d getPosAtTime(long time);

    public Vec3d getVelocityAtTime(long time);

    public Vec3d getInitialPosition();

    public Vec3d getInitialVelocity();

    public Vec3d getFinalPosition();

    public Vec3d getFinalVelocity();

    public long getInitialTime();

    public long getFinalTime();

    public boolean loops();

    public void readFromNBT(NBTTagCompound nbt);

    public NBTTagCompound writeToNBT(NBTTagCompound nbt);

    default void deserializeNBT(NBTTagCompound nbt)
    {
        this.readFromNBT(nbt);
    }

    default NBTTagCompound serializeNBT()
    {
        return this.writeToNBT(new NBTTagCompound());
    }

}
