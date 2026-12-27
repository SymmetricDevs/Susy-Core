package supersymmetry.common.warfare.simulations.trajectories;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;

import supersymmetry.api.warfare.simulation.trajectory.ITrajectory;

public class TrajectoryMissile implements ITrajectory {

    protected Vec3d initialPos;
    protected Vec3d finalPos;
    protected double v;
    protected double h;
    protected long startTime;
    protected long endTime;

    private double totalTime;

    public TrajectoryMissile(Vec3d inPos, Vec3d finalPos, double v, double h, long startTime, long endTime) {
        this.initialPos = inPos;
        this.finalPos = finalPos;
        this.v = Math.abs(v);
        this.h = Math.abs(h);
        this.startTime = startTime;
        this.endTime = endTime;
        this.totalTime = (endTime - startTime) * SECONDS_PER_TICK;
    }

    @Override
    public Vec3d getPosAtTime(long time) {
        double t = time * SECONDS_PER_TICK;
        return finalPos.subtract(initialPos).normalize().scale(v * t).add(0,
                h * Math.pow(Math.sin(Math.PI * t / this.totalTime), 0.1), 0);
    }

    @Override
    public Vec3d getVelocityAtTime(long time) {
        double t = time * SECONDS_PER_TICK;
        return finalPos.subtract(initialPos).normalize().scale(v).add(0, h * 0.1 * Math.PI / this.totalTime *
                Math.cos(Math.PI * t / this.totalTime) * Math.pow(Math.sin(Math.PI * t / this.totalTime), -0.9), 0);
    }

    @Override
    public Vec3d getInitialPosition() {
        return initialPos;
    }

    @Override
    public Vec3d getInitialVelocity() {
        return new Vec3d(0, this.v, 0);
    }

    @Override
    public Vec3d getFinalPosition() {
        return this.finalPos;
    }

    @Override
    public Vec3d getFinalVelocity() {
        return new Vec3d(0, -this.v, 0);
    }

    @Override
    public long getInitialTime() {
        return startTime;
    }

    @Override
    public long getFinalTime() {
        return endTime;
    }

    @Override
    public boolean loops() {
        return false;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        this.initialPos = new Vec3d(
                nbt.getDouble("initialPosX"),
                nbt.getDouble("initialPosY"),
                nbt.getDouble("initialPosZ"));
        this.finalPos = new Vec3d(
                nbt.getDouble("finalPosX"),
                nbt.getDouble("finalPosY"),
                nbt.getDouble("finalPosZ"));
        this.v = Math.abs(nbt.getDouble("v"));
        this.h = Math.abs(nbt.getDouble("h"));
        this.startTime = nbt.getLong("startTime");
        this.endTime = nbt.getLong("endTime");
        this.totalTime = nbt.getDouble("totalTime");
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setDouble("initialPosX", initialPos.x);
        nbt.setDouble("initialPosY", initialPos.y);
        nbt.setDouble("initialPosZ", initialPos.z);
        nbt.setDouble("finalPosX", finalPos.x);
        nbt.setDouble("finalPosY", finalPos.y);
        nbt.setDouble("finalPosZ", finalPos.z);
        nbt.setDouble("v", v);
        nbt.setDouble("h", h);
        nbt.setLong("startTime", startTime);
        nbt.setLong("endTime", endTime);
        nbt.setDouble("totalTime", totalTime);
        return nbt;
    }
}
