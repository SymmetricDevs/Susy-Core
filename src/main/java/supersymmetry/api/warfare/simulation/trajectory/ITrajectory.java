package supersymmetry.api.warfare.simulation.trajectory;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.common.util.INBTSerializable;

public interface ITrajectory extends INBTSerializable<NBTTagCompound> {

    public Vec3d getPosAtTime(long time);

    public Vec3d getVelocityAtTime(long time);

    public boolean loops();

}
