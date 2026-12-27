package supersymmetry.common.warfare.payload.components;

import java.util.Objects;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

import gregtech.api.GregTechAPI;
import gregtech.api.unification.OreDictUnifier;
import gregtech.api.unification.material.Material;
import supersymmetry.api.unification.material.properties.DensityProperty;
import supersymmetry.api.unification.material.properties.ExplosiveProperty;
import supersymmetry.api.unification.material.properties.SuSyMaterialProperties;
import supersymmetry.api.unification.ore.SusyOrePrefix;
import supersymmetry.api.util.SusyUnits;
import supersymmetry.api.warfare.payload.PayloadComponent;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadValidationContext;
import supersymmetry.api.warfare.payload.VolumeSpec;

/**
 * Explosive charge component.
 * <p>
 * The charge shape is fixed: a right circular cylinder whose height equals its diameter. Its
 * occupied volume comes from the component's {@link VolumeSpec}; the cylinder's diameter, radius
 * and height are derived from that volume and the fixed aspect ratio, so fractional sizing scales
 * the charge with the selected envelope. The physical inputs taken from the charge material are its mass density,
 * energy density, molar mass, detonation speed and sensitivity.
 */
public final class ExplosiveChargeComponent extends PayloadComponent {

    /** Fixed cylinder height divided by cylinder diameter. */
    public static final double HEIGHT_TO_DIAMETER_RATIO = 1.0D;

    /** NBT key holding the stable GregTech material registry key. */
    public static final String NBT_MATERIAL = "material";

    /** Diagnostic code for a charge material key that is not registered. */
    public static final String DIAGNOSTIC_UNKNOWN_MATERIAL = "unknown_material";
    /** Diagnostic code for a charge material without a density property. */
    public static final String DIAGNOSTIC_MISSING_DENSITY = "missing_density";
    /** Diagnostic code for a charge material whose density value is not usable. */
    public static final String DIAGNOSTIC_INVALID_DENSITY = "invalid_density";
    /** Diagnostic code for a charge material without an explosive property. */
    public static final String DIAGNOSTIC_MISSING_EXPLOSIVE = "missing_explosive";
    /** Diagnostic code for an explosive property whose energy density is not usable. */
    public static final String DIAGNOSTIC_INVALID_ENERGY_DENSITY = "invalid_energy_density";
    /** Diagnostic code for an explosive property whose molar mass is not usable. */
    public static final String DIAGNOSTIC_INVALID_MOLAR_MASS = "invalid_molar_mass";
    /** Diagnostic code for an explosive property whose detonation speed is not usable. */
    public static final String DIAGNOSTIC_INVALID_DETONATION_SPEED = "invalid_detonation_speed";

    private String materialKey;
    private @Nullable Material material;

    ExplosiveChargeComponent(ExplosiveChargeComponentType type) {
        super(type);
        this.materialKey = "";
    }

    ExplosiveChargeComponent(ExplosiveChargeComponentType type, VolumeSpec volumeSpec, String materialKey,
                             @Nullable Material material) {
        super(type, volumeSpec);
        this.materialKey = requireNonEmpty(materialKey);
        if (material != null && !this.materialKey.equals(material.getRegistryName())) {
            throw new IllegalArgumentException("Charge material '" + material.getRegistryName() +
                    "' does not match stored material key '" + this.materialKey + "'");
        }
        this.material = material;
    }

    /**
     * @return the resolved charge material, or {@code null} if its key is not registered
     */
    public @Nullable Material getMaterial() {
        return material;
    }

    /**
     * @return the stable registry key of the charge material stored in NBT
     */
    public String getMaterialKey() {
        return materialKey;
    }

    /**
     * Returns a fresh finished item stack for this charge's material.
     *
     * @return an explosive charge item stack corresponding to this component's material
     * @throws IllegalStateException if the material is unregistered or has no registered charge
     *                               item
     */
    @Override
    public ItemStack getItemStack() {
        Material material = requireMaterial();
        ItemStack stack = OreDictUnifier.get(SusyOrePrefix.chargeExplosive, material);
        if (stack.isEmpty()) {
            throw new IllegalStateException("Charge material '" + materialKey +
                    "' has no registered explosive charge item");
        }
        return stack;
    }

    /**
     * Derives the charge cylinder's diameter from the resolved volume and fixed aspect ratio. A
     * cylinder with diameter {@code D} and height {@code H = HEIGHT_TO_DIAMETER_RATIO * D} has
     * volume {@code pi / 4 * D^2 * H}.
     *
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return cylinder diameter in metres, or zero for a zero-volume component
     */
    public double getDiameterMetres(@Nullable PayloadEnvelope envelope) {
        double volume = getResolvedVolumeCubicMetres(envelope);
        if (volume == 0.0D) {
            return 0.0D;
        }
        return Math.cbrt(4.0D * volume / (Math.PI * HEIGHT_TO_DIAMETER_RATIO));
    }

    /**
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return cylinder radius in metres, or zero for a zero-volume component
     */
    public double getRadiusMetres(@Nullable PayloadEnvelope envelope) {
        return getDiameterMetres(envelope) / 2.0D;
    }

    /**
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return cylinder height in metres, or zero for a zero-volume component
     */
    public double getHeightMetres(@Nullable PayloadEnvelope envelope) {
        return getDiameterMetres(envelope) * HEIGHT_TO_DIAMETER_RATIO;
    }

    /**
     * @return the charge material's density in grams per cubic centimetre
     * @throws IllegalStateException if the material is unregistered or has no density property
     */
    public double getDensityGramsPerCubicCentimetre() {
        Material material = requireMaterial();
        DensityProperty density = SuSyMaterialProperties.getDensity(material);
        if (density == null) {
            throw new IllegalStateException("Charge material '" + materialKey + "' has no density property");
        }
        return density.getDensity();
    }

    /**
     * @return the charge material's energy density in joules per kilogram
     * @throws IllegalStateException if the material is unregistered or has no explosive property
     */
    public double getEnergyDensityJoulesPerKilogram() {
        return requireExplosiveProperty().getEnergyDensity();
    }

    /**
     * @return the charge material's molar mass in grams per mole
     * @throws IllegalStateException if the material is unregistered or has no explosive property
     */
    public double getMolarMassGramsPerMole() {
        return requireExplosiveProperty().getMolarMass();
    }

    /**
     * @return the charge material's detonation speed in metres per second
     * @throws IllegalStateException if the material is unregistered or has no explosive property
     */
    public double getDetonationSpeedMetresPerSecond() {
        return requireExplosiveProperty().getSpeed();
    }

    /**
     * @return {@code true} if the charge material is treated as sensitive
     * @throws IllegalStateException if the material is unregistered or has no explosive property
     */
    public boolean isSensitive() {
        return requireExplosiveProperty().isSensitive();
    }

    /**
     * Computes the charge's mass from its material density and resolved occupied volume.
     *
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return the charge mass in kilograms
     * @throws IllegalStateException if the material is unregistered or lacks density, or if a
     *                               fractional volume has no envelope
     */
    @Override
    public double getMassKilograms(@Nullable PayloadEnvelope envelope) {
        return SusyUnits.massKilograms(getDensityGramsPerCubicCentimetre(),
                getResolvedVolumeCubicMetres(envelope));
    }

    /**
     * Computes the charge's total chemical energy from its mass and material energy density.
     *
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return the total chemical energy in joules
     * @throws IllegalStateException if the material is unregistered or lacks density or explosive
     *                               properties, or if a fractional volume has no envelope
     */
    public double getTotalChemicalEnergyJoules(@Nullable PayloadEnvelope envelope) {
        return getMassKilograms(envelope) * getEnergyDensityJoulesPerKilogram();
    }

    @Override
    protected void writeComponentData(NBTTagCompound tag) {
        tag.setString(NBT_MATERIAL, materialKey);
    }

    @Override
    protected void readComponentData(NBTTagCompound tag) {
        if (!tag.hasKey(NBT_MATERIAL, Constants.NBT.TAG_STRING)) {
            throw new IllegalArgumentException("Explosive charge component is missing its material key");
        }
        String parsedMaterialKey = tag.getString(NBT_MATERIAL);
        if (parsedMaterialKey.isEmpty()) {
            throw new IllegalArgumentException("Explosive charge component material key must not be empty");
        }
        try {
            new ResourceLocation(parsedMaterialKey);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid explosive charge material key '" +
                    parsedMaterialKey + "'", e);
        }
        Material parsedMaterial = GregTechAPI.materialManager.getMaterial(parsedMaterialKey);
        this.materialKey = parsedMaterialKey;
        this.material = parsedMaterial;
    }

    @Override
    protected void validateComponent(PayloadValidationContext context) {
        Material material = this.material;
        if (material == null) {
            context.error(DIAGNOSTIC_UNKNOWN_MATERIAL,
                    "Charge material '" + materialKey + "' is not registered");
            return;
        }
        DensityProperty density = SuSyMaterialProperties.getDensity(material);
        if (density == null) {
            context.error(DIAGNOSTIC_MISSING_DENSITY,
                    "Charge material '" + materialKey + "' has no density property");
        } else if (!Double.isFinite(density.getDensity()) || density.getDensity() <= 0.0D) {
            context.error(DIAGNOSTIC_INVALID_DENSITY,
                    "Charge material '" + materialKey + "' has an invalid density");
        }
        ExplosiveProperty explosive = SuSyMaterialProperties.getExplosive(material);
        if (explosive == null) {
            context.error(DIAGNOSTIC_MISSING_EXPLOSIVE,
                    "Charge material '" + materialKey + "' has no explosive property");
            return;
        }
        if (!Double.isFinite(explosive.getEnergyDensity()) || explosive.getEnergyDensity() <= 0.0D) {
            context.error(DIAGNOSTIC_INVALID_ENERGY_DENSITY,
                    "Charge material '" + materialKey + "' has an invalid energy density");
        }
        if (!Double.isFinite(explosive.getMolarMass()) || explosive.getMolarMass() <= 0.0D) {
            context.error(DIAGNOSTIC_INVALID_MOLAR_MASS,
                    "Charge material '" + materialKey + "' has an invalid molar mass");
        }
        if (!Double.isFinite(explosive.getSpeed()) || explosive.getSpeed() <= 0.0D) {
            context.error(DIAGNOSTIC_INVALID_DETONATION_SPEED,
                    "Charge material '" + materialKey + "' has an invalid detonation speed");
        }
    }

    private Material requireMaterial() {
        if (material == null) {
            throw new IllegalStateException("Charge material '" + materialKey + "' is not registered");
        }
        return material;
    }

    private ExplosiveProperty requireExplosiveProperty() {
        Material material = requireMaterial();
        ExplosiveProperty explosive = SuSyMaterialProperties.getExplosive(material);
        if (explosive == null) {
            throw new IllegalStateException("Charge material '" + materialKey + "' has no explosive property");
        }
        return explosive;
    }

    private static String requireNonEmpty(String value) {
        Objects.requireNonNull(value, "Charge material key must not be null");
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Charge material key must not be empty");
        }
        return value;
    }

    @Override
    public String toString() {
        return "ExplosiveChargeComponent{material=" + materialKey +
                ", volume=" + getVolumeSpec() + "}";
    }

    @Override
    public String getTooltipString(@Nullable PayloadEnvelope envelope) {
        return I18n.format("susy.shell.tooltip.component.explosive_charge",
                materialName(this.getMaterial(), this.getMaterialKey()),
                formatResolvedVolume(this, envelope),
                formatResolvedMass(this, envelope));
    }
}
