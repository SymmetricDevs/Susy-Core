package supersymmetry.api.warfare.simulation.trajectory;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.util.INBTSerializable;

public interface ITrajectory extends INBTSerializable<NBTTagCompound> {

    double TICKS_PER_SECOND = 20.0;
    double SECONDS_PER_TICK = 1.0 / TICKS_PER_SECOND;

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

    /**
     * Converts a global simulation time to the number of seconds elapsed since {@link #getInitialTime()}.
     *
     * @param time
     *             the global simulation time, in ticks (twentieths of a second)
     * @return the elapsed time in seconds, which may be negative if {@code time} precedes the
     *         start of the trajectory
     */
    default double elapsedSeconds(long time) {
        return (time - getInitialTime()) * SECONDS_PER_TICK;
    }

}
