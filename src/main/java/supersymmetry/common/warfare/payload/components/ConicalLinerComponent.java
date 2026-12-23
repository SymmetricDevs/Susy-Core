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
import supersymmetry.api.unification.material.properties.ElasticityProperty;
import supersymmetry.api.unification.material.properties.SuSyMaterialProperties;
import supersymmetry.api.unification.ore.SusyOrePrefix;
import supersymmetry.api.util.SusyUnits;
import supersymmetry.api.warfare.payload.PayloadComponent;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadValidationContext;
import supersymmetry.api.warfare.payload.VolumeSpec;

/**
 * Conical shaped-charge liner component.
 * <p>
 * The liner shape is fixed: a hollow conical shell with a 60 degree full apex angle and a fixed
 * radial wall-thickness fraction of its outer base radius. Its occupied volume comes from the
 * component's {@link VolumeSpec}; the cone's outer radius, height and base wall thickness are
 * derived from that volume and the fixed shape. With fractional sizing, radius and height scale
 * with the envelope's linear size and therefore the wall thickness scales linearly with it too.
 * The physical inputs taken from the liner material are its mass density and its empirical
 * ductility index (from the elasticity property).
 */
public final class ConicalLinerComponent extends PayloadComponent {

    /** Fixed full cone apex angle in degrees. */
    public static final double CONE_ANGLE_DEGREES = 60.0D;
    /** Fixed radial wall thickness at the cone base as a fraction of the outer base radius. */
    public static final double WALL_THICKNESS_RATIO = 0.05D;

    /** NBT key holding the stable GregTech material registry key. */
    public static final String NBT_MATERIAL = "material";

    /** Diagnostic code for a liner material key that is not registered. */
    public static final String DIAGNOSTIC_UNKNOWN_MATERIAL = "unknown_material";
    /** Diagnostic code for a liner material without a density property. */
    public static final String DIAGNOSTIC_MISSING_DENSITY = "missing_density";
    /** Diagnostic code for a liner material whose density value is not usable. */
    public static final String DIAGNOSTIC_INVALID_DENSITY = "invalid_density";
    /** Diagnostic code for a liner material without an elasticity property. */
    public static final String DIAGNOSTIC_MISSING_ELASTICITY = "missing_elasticity";
    /** Diagnostic code for an elasticity property whose ductility index is not usable. */
    public static final String DIAGNOSTIC_INVALID_DUCTILITY = "invalid_ductility";

    private static final double TAN_HALF_CONE_ANGLE = Math.tan(Math.toRadians(CONE_ANGLE_DEGREES / 2.0D));
    private static final double CONE_SHAPE_FACTOR = WALL_THICKNESS_RATIO * (2.0D - WALL_THICKNESS_RATIO);

    private String materialKey;
    private @Nullable Material material;

    ConicalLinerComponent(ConicalLinerComponentType type) {
        super(type);
        this.materialKey = "";
    }

    ConicalLinerComponent(ConicalLinerComponentType type, VolumeSpec volumeSpec, String materialKey,
                          @Nullable Material material) {
        super(type, volumeSpec);
        this.materialKey = requireNonEmpty(materialKey);
        if (material != null && !this.materialKey.equals(material.getRegistryName())) {
            throw new IllegalArgumentException("Liner material '" + material.getRegistryName() +
                    "' does not match stored material key '" + this.materialKey + "'");
        }
        this.material = material;
    }

    /**
     * @return the resolved liner material, or {@code null} if its key is not registered
     */
    public @Nullable Material getMaterial() {
        return material;
    }

    /**
     * @return the stable registry key of the liner material stored in NBT
     */
    public String getMaterialKey() {
        return materialKey;
    }

    /**
     * Returns a fresh finished item stack for this liner's material.
     *
     * @return a conical liner item stack corresponding to this component's material
     * @throws IllegalStateException if the material is unregistered or has no registered liner
     *                               item
     */
    @Override
    public ItemStack getItemStack() {
        Material material = requireMaterial();
        ItemStack stack = OreDictUnifier.get(SusyOrePrefix.linerConical, material);
        if (stack.isEmpty()) {
            throw new IllegalStateException("Liner material '" + materialKey +
                    "' has no registered conical liner item");
        }
        return stack;
    }

    /**
     * Derives the cone's outer base radius from the resolved volume and fixed shape. The liner
     * is modeled as the difference between an outer cone and a coaxial inner cone with the same
     * height and apex, giving a volume of
     * {@code pi / 3 * H * R^2 * (2k - k^2)} with {@code H = R / tan(CONE_ANGLE_DEGREES / 2)} and
     * {@code k = WALL_THICKNESS_RATIO}.
     *
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return outer base radius in metres, or zero for a zero-volume component
     */
    public double getOuterRadiusMetres(@Nullable PayloadEnvelope envelope) {
        double volume = getResolvedVolumeCubicMetres(envelope);
        if (volume == 0.0D) {
            return 0.0D;
        }
        return Math.cbrt(3.0D * volume * TAN_HALF_CONE_ANGLE / (Math.PI * CONE_SHAPE_FACTOR));
    }

    /**
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return cone height in metres, or zero for a zero-volume component
     */
    public double getHeightMetres(@Nullable PayloadEnvelope envelope) {
        return getOuterRadiusMetres(envelope) / TAN_HALF_CONE_ANGLE;
    }

    /**
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return radial wall thickness at the cone base in metres
     */
    public double getWallThicknessMetres(@Nullable PayloadEnvelope envelope) {
        return getOuterRadiusMetres(envelope) * WALL_THICKNESS_RATIO;
    }

    /**
     * @return the liner material's density in grams per cubic centimetre
     * @throws IllegalStateException if the material is unregistered or has no density property
     */
    public double getDensityGramsPerCubicCentimetre() {
        Material material = requireMaterial();
        DensityProperty density = SuSyMaterialProperties.getDensity(material);
        if (density == null) {
            throw new IllegalStateException("Liner material '" + materialKey + "' has no density property");
        }
        return density.getDensity();
    }

    /**
     * @return the liner material's empirical ductility index from 0 (brittle) to 1 (ductile)
     * @throws IllegalStateException if the material is unregistered or has no elasticity property
     */
    public double getEmpiricalDuctilityIndex() {
        Material material = requireMaterial();
        ElasticityProperty elasticity = SuSyMaterialProperties.getElasticity(material);
        if (elasticity == null) {
            throw new IllegalStateException("Liner material '" + materialKey + "' has no elasticity property");
        }
        return elasticity.getDuctility();
    }

    /**
     * Computes the liner's mass from its material density and resolved occupied volume.
     *
     * @param envelope selected payload envelope, or {@code null} when none is needed
     * @return the liner mass in kilograms
     * @throws IllegalStateException if the material is unregistered or lacks density, or if a
     *                               fractional volume has no envelope
     */
    @Override
    public double getMassKilograms(@Nullable PayloadEnvelope envelope) {
        return SusyUnits.massKilograms(getDensityGramsPerCubicCentimetre(),
                getResolvedVolumeCubicMetres(envelope) * 0.05);
    }

    @Override
    protected void writeComponentData(NBTTagCompound tag) {
        tag.setString(NBT_MATERIAL, materialKey);
    }

    @Override
    protected void readComponentData(NBTTagCompound tag) {
        if (!tag.hasKey(NBT_MATERIAL, Constants.NBT.TAG_STRING)) {
            throw new IllegalArgumentException("Conical liner component is missing its material key");
        }
        String parsedMaterialKey = tag.getString(NBT_MATERIAL);
        if (parsedMaterialKey.isEmpty()) {
            throw new IllegalArgumentException("Conical liner component material key must not be empty");
        }
        try {
            new ResourceLocation(parsedMaterialKey);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid conical liner material key '" + parsedMaterialKey + "'", e);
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
                    "Liner material '" + materialKey + "' is not registered");
            return;
        }
        DensityProperty density = SuSyMaterialProperties.getDensity(material);
        if (density == null) {
            context.error(DIAGNOSTIC_MISSING_DENSITY,
                    "Liner material '" + materialKey + "' has no density property");
        } else if (!Double.isFinite(density.getDensity()) || density.getDensity() <= 0.0D) {
            context.error(DIAGNOSTIC_INVALID_DENSITY,
                    "Liner material '" + materialKey + "' has an invalid density");
        }
        ElasticityProperty elasticity = SuSyMaterialProperties.getElasticity(material);
        if (elasticity == null) {
            context.error(DIAGNOSTIC_MISSING_ELASTICITY,
                    "Liner material '" + materialKey + "' has no elasticity property");
        } else {
            double ductility = elasticity.getDuctility();
            if (!Double.isFinite(ductility) || ductility < 0.0D || ductility > 1.0D) {
                context.error(DIAGNOSTIC_INVALID_DUCTILITY,
                        "Liner material '" + materialKey + "' has an invalid ductility index");
            }
        }
    }

    private Material requireMaterial() {
        if (material == null) {
            throw new IllegalStateException("Liner material '" + materialKey + "' is not registered");
        }
        return material;
    }

    private static String requireNonEmpty(String value) {
        Objects.requireNonNull(value, "Liner material key must not be null");
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Liner material key must not be empty");
        }
        return value;
    }

    @Override
    public String toString() {
        return "ConicalLinerComponent{material=" + materialKey +
                ", volume=" + getVolumeSpec() + "}";
    }

    @Override
    public String getTooltipString(@Nullable PayloadEnvelope envelope) {
        return I18n.format("susy.shell.tooltip.component.conical_liner",
                materialName(this.getMaterial(), this.getMaterialKey()),
                formatResolvedVolume(this, envelope),
                formatResolvedMass(this, envelope));
    }
}
