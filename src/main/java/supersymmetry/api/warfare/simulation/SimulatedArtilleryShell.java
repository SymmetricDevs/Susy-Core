package supersymmetry.api.warfare.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

import supersymmetry.Supersymmetry;
import supersymmetry.api.sound.SoundProfiles;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.api.warfare.payload.IPayloadVector;
import supersymmetry.api.warfare.payload.Payload;
import supersymmetry.api.warfare.payload.PayloadFactory;
import supersymmetry.api.warfare.simulation.trajectory.RayCastingHelper;
import supersymmetry.common.sound.SoundPropagation;
import supersymmetry.common.warfare.simulations.trajectories.TrajectoryBallistic;

/**
 * An artillery shell following an ideal ballistic trajectory. The shell is registered with the
 * simulation at launch and an event is scheduled for the impact time. When that event is processed
 * the shell explodes at its target and is removed from the simulation
 */
public class SimulatedArtilleryShell extends SimulatedObject implements IPayloadVector {

    public static final String TYPE = Supersymmetry.MODID + ":artillery_shell";
    public static final String NBT_PAYLOAD = "payload";

    private TrajectoryBallistic trajectory;
    private @Nullable Payload payload;

    public SimulatedArtilleryShell(Ownership ownership, Vec3d initialPos, Vec3d initialVel, Vec3d finalPos, double g,
                                   long startTime, long endTime) {
        super(ownership, initialPos);
        this.trajectory = new TrajectoryBallistic(initialPos, initialVel, finalPos, g, startTime, endTime);
    }

    public SimulatedArtilleryShell(NBTTagCompound nbt) {
        super(nbt);
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        super.writeToNBT(nbt);
        if (payload != null) {
            nbt.setTag(NBT_PAYLOAD, payload.serializeNBT());
        }
        return trajectory.writeToNBT(nbt);
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        super.readFromNBT(nbt);
        this.trajectory = new TrajectoryBallistic();
        this.trajectory.readFromNBT(nbt);
        if (nbt.hasKey(NBT_PAYLOAD, Constants.NBT.TAG_COMPOUND)) {
            this.payload = PayloadFactory.readFromNbt(nbt.getCompoundTag(NBT_PAYLOAD));
        } else {
            this.payload = null;
        }
    }

    @Override
    public Vec3d getPos(long time) {
        return this.trajectory.getPosAtTime(time);
    }

    @Override
    public void runLogic(World world, SimulationEvent event) {
        Vec3d hitPoint = RayCastingHelper.getLastSegmentImpact(world, trajectory.getFinalPosition(),
                trajectory.getFinalVelocity(), 64.0D);
        // TODO: Custom explosions, these ones still play the vanilla sound
        world.createExplosion(null, hitPoint.x, hitPoint.y, hitPoint.z, 8, true);
        SoundPropagation.emit(world, hitPoint, SoundProfiles.ARTILLERY_IMPACT, 1.0D);
    }

    @Override
    public void setPayload(@Nullable Payload payload) {
        this.payload = payload;
    }

    @Override
    public @Nullable Payload getPayload() {
        return payload;
    }
}
