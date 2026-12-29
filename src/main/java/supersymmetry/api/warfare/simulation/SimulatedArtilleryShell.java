package supersymmetry.api.warfare.simulation;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

import gregtech.api.GregTechAPI;
import gregtech.api.unification.material.Material;
import supersymmetry.Supersymmetry;
import supersymmetry.api.sound.SoundProfiles;
import supersymmetry.api.unification.material.properties.EMProperty;
import supersymmetry.api.unification.material.properties.SuSyMaterialProperties;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.api.warfare.payload.IPayloadVector;
import supersymmetry.api.warfare.payload.Payload;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadFactory;
import supersymmetry.api.warfare.sensors.DetectionChannelRegistry;
import supersymmetry.api.warfare.sensors.DetectionSignature;
import supersymmetry.api.warfare.sensors.ITrajectoryProvider;
import supersymmetry.api.warfare.simulation.trajectory.ITrajectory;
import supersymmetry.api.warfare.simulation.trajectory.RayCastingHelper;
import supersymmetry.common.sound.SoundPropagation;
import supersymmetry.common.warfare.simulations.trajectories.TrajectoryBallistic;

/**
 * An artillery shell following an ideal ballistic trajectory. The shell is registered with the
 * simulation at launch and an event is scheduled for the impact time. When that event is processed
 * the shell explodes at its target and is removed from the simulation
 */
public class SimulatedArtilleryShell extends SimulatedObject implements IPayloadVector, ITrajectoryProvider {

    public static final String TYPE = Supersymmetry.MODID + ":artillery_shell";
    public static final String NBT_PAYLOAD = "payload";
    public static final String NBT_CASING_MATERIAL = "casingMaterial";

    /**
     * Starter baseline cross-sections for a reference-size artillery shell; values are placeholders
     * until signature balancing.
     */
    private static final float BASE_RADAR_SIGNATURE = 0.05F;
    private static final float BASE_IR_SIGNATURE = 0.2F;
    /** Reference casing density (steel) in grams per cubic centimetre for signature scaling. */
    private static final double REFERENCE_CASING_DENSITY_G_PER_CM3 = 7.85D;

    private TrajectoryBallistic trajectory;
    private @Nullable Payload payload;
    private @Nullable Material casingMaterial;

    /**
     * Creates an artillery shell. Derived properties such as the detection signature are assigned
     * in {@link #onCreation()} once the shell is added to a simulation.
     */
    public SimulatedArtilleryShell(Ownership ownership, Vec3d initialPos, Vec3d initialVel, Vec3d finalPos, double g,
                                   long startTime, long endTime) {
        super(ownership, initialPos);
        this.trajectory = new TrajectoryBallistic(initialPos, initialVel, finalPos, g, startTime, endTime);
    }

    public SimulatedArtilleryShell(NBTTagCompound nbt) {
        super(nbt);
    }

    @Override
    public void onCreation() {
        setDetectionSignature(buildDetectionSignature(payload, casingMaterial));
    }

    /**
     * Sets the casing material used to derive the shell's detection signature. Intended to be
     * called before the shell is added to a simulation.
     *
     * @param casingMaterial
     *                       casing material, or {@code null} if unavailable
     */
    public void setCasingMaterial(@Nullable Material casingMaterial) {
        this.casingMaterial = casingMaterial;
        refreshDetectionSignatureIfCreated();
    }

    /**
     * Recomputes the detection signature only if this shell already has a simulation ID, meaning it
     * has passed through {@link #onCreation()}.
     */
    private void refreshDetectionSignatureIfCreated() {
        if (getID() != UNASSIGNED_ID) {
            setDetectionSignature(buildDetectionSignature(payload, casingMaterial));
        }
    }

    /**
     * Builds the detection signature for a shell from its payload envelope's size class, the casing
     * material's electromagnetic reflectance and the casing colour darkness. The scaling is
     * intentionally placeholder balance logic.
     *
     * @param payload
     *                       payload supplying the shell envelope, or {@code null}
     * @param casingMaterial
     *                       casing material supplying EM and colour properties, or {@code null}
     * @return the derived detection signature
     */
    private static DetectionSignature buildDetectionSignature(@Nullable Payload payload,
                                                              @Nullable Material casingMaterial) {
        double sizeRatio = 1.0D;
        if (payload != null) {
            PayloadEnvelope envelope = payload.getEnvelope();
            if (envelope != null) {
                double volume = envelope.getVolumeCubicMetres();
                double referenceVolume = envelope.getType().getReferenceCavityVolumeCubicMetres();
                if (Double.isFinite(volume) && volume > 0.0D &&
                        Double.isFinite(referenceVolume) && referenceVolume > 0.0D) {
                    sizeRatio = Math.cbrt(volume / referenceVolume);
                }
            }
        }
        double radarMaterialFactor = 1.0D;
        double irMaterialFactor = 1.0D;
        if (casingMaterial != null) {
            irMaterialFactor = getIrMaterialFactor(casingMaterial);
            EMProperty em = SuSyMaterialProperties.getEM(casingMaterial);
            if (em != null) {
                radarMaterialFactor = em.getReflectedFraction();
            }
        }

        double sizeArea = sizeRatio * sizeRatio;
        float radar = (float) (BASE_RADAR_SIGNATURE * sizeArea * radarMaterialFactor);
        float ir = (float) (BASE_IR_SIGNATURE * sizeArea * irMaterialFactor);
        return DetectionSignature.builder()
                .set(DetectionChannelRegistry.RADAR, radar)
                .set(DetectionChannelRegistry.IR, ir)
                .build();
    }

    /**
     * Converts a casing material's RGB colour into an IR factor: black returns {@code 1}, white
     * returns {@code 0}, and values in between scale linearly with brightness.
     *
     * @param casingMaterial
     *                       casing material supplying the RGB colour
     * @return the IR multiplicative factor in {@code [0, 1]}
     */
    private static double getIrMaterialFactor(Material casingMaterial) {
        int rgb = casingMaterial.getMaterialRGB();
        int red = (rgb >> 16) & 0xFF;
        int green = (rgb >> 8) & 0xFF;
        int blue = rgb & 0xFF;
        double brightness = (red + green + blue) / (3.0D * 255.0D);
        return 1.0D - brightness;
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
        if (casingMaterial != null) {
            nbt.setString(NBT_CASING_MATERIAL, casingMaterial.getRegistryName());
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
        this.casingMaterial = readCasingMaterial(nbt);
        // Old saves did not store a signature; derive a best-effort one from the restored properties.
        if (getDetectionSignature().isEmpty()) {
            setDetectionSignature(buildDetectionSignature(payload, casingMaterial));
        }
    }

    private static @Nullable Material readCasingMaterial(NBTTagCompound nbt) {
        if (!nbt.hasKey(NBT_CASING_MATERIAL, Constants.NBT.TAG_STRING)) {
            return null;
        }
        String key = nbt.getString(NBT_CASING_MATERIAL);
        if (key.isEmpty()) {
            return null;
        }
        try {
            new ResourceLocation(key);
            return GregTechAPI.materialManager.getMaterial(key);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public Vec3d getPos(long time) {
        return this.trajectory.getPosAtTime(time);
    }

    @Override
    public @Nullable ITrajectory getTrajectory() {
        return trajectory;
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
        refreshDetectionSignatureIfCreated();
    }

    @Override
    public @Nullable Payload getPayload() {
        return payload;
    }
}
