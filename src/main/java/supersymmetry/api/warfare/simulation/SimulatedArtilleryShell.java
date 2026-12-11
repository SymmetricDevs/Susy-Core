package supersymmetry.api.warfare.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import supersymmetry.common.warfare.simulations.trajectories.TrajectoryBallistic;

public class SimulatedArtilleryShell extends SimulatedObject {

    private TrajectoryBallistic trajectory;

    public SimulatedArtilleryShell(Vec3d initialPos, Vec3d initialVel, Vec3d finalPos, double g, long startTime, long endTime) {
        super(initialPos);
        this.trajectory = new TrajectoryBallistic(initialPos, initialVel, finalPos, g, startTime, endTime);
    }

    public SimulatedArtilleryShell(NBTTagCompound nbt) {
        super(nbt);
    }

    @Override
    public String getType() {
        return "artilleryShell";
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        return trajectory.writeToNBT(nbt);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        this.trajectory = new TrajectoryBallistic();
        this.trajectory.readFromNBT(nbt);
    }

    @Override
    public Vec3d getPos(long time) {
        return this.trajectory.getPosAtTime(time);
    }

    @Override
    public void runLogic(World world) {
        Vec3d hitPoint = trajectory.getFinalPosition();
        world.createExplosion(null, hitPoint.x, hitPoint.y, hitPoint.z, 8, true);
    }
}
