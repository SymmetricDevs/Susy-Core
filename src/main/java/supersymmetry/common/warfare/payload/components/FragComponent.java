package supersymmetry.common.warfare.payload.components;

import gregtech.api.GregTechAPI;
import gregtech.api.unification.OreDictUnifier;
import gregtech.api.unification.material.Material;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants;
import org.jspecify.annotations.Nullable;
import supersymmetry.api.unification.material.properties.DensityProperty;
import supersymmetry.api.unification.material.properties.SuSyMaterialProperties;
import supersymmetry.api.unification.ore.SusyOrePrefix;
import supersymmetry.api.util.SusyUnits;
import supersymmetry.api.warfare.payload.PayloadComponent;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadValidationContext;
import supersymmetry.api.warfare.payload.VolumeSpec;

import java.util.Objects;

public final class FragComponent extends PayloadComponent {

    public static final String NBT_MATERIAL = "material";

    public static final String DIAGNOSTIC_UNKNOWN_MATERIAL = "unknown_material";
    public static final String DIAGNOSTIC_MISSING_DENSITY = "missing_density";
    public static final String DIAGNOSTIC_INVALID_DENSITY = "invalid_density";

    private String materialKey;
    private @Nullable Material material;

    FragComponent(FragComponentType type) {
        super(type);
        this.materialKey = "";
    }

    FragComponent(FragComponentType type, VolumeSpec volumeSpec, String materialKey,
                     @Nullable Material material) {
        super(type, volumeSpec);
        this.materialKey = requireNonEmpty(materialKey);
        if (material != null && !this.materialKey.equals(material.getRegistryName())) {
            throw new IllegalArgumentException("Frag material '" + material.getRegistryName() +
                    "' does not match stored material key '" + this.materialKey + "'");
        }
        this.material = material;
    }

    public @Nullable Material getMaterial() {
        return material;
    }

    public String getMaterialKey() {
        return materialKey;
    }

    @Override
    public ItemStack getItemStack() {
        Material material = requireMaterial();
        ItemStack stack = OreDictUnifier.get(SusyOrePrefix.bearingBall, material);
        if (stack.isEmpty()) {
            throw new IllegalStateException("Frag material '" + materialKey +
                    "' has no registered ball bearing item");
        }
        return stack;
    }

    public double getDensityGramsPerCubicCentimetre() {
        Material material = requireMaterial();
        DensityProperty density = SuSyMaterialProperties.getDensity(material);
        if (density == null) {
            throw new IllegalStateException("Frag material '" + materialKey + "' has no density property");
        }
        return density.getDensity();
    }

    @Override
    public double getMassKilograms(@Nullable PayloadEnvelope envelope) {
        return SusyUnits.massKilograms(getDensityGramsPerCubicCentimetre(),
                getResolvedVolumeCubicMetres(envelope));
    }

    @Override
    protected void writeComponentData(NBTTagCompound tag) {
        tag.setString(NBT_MATERIAL, materialKey);
    }

    @Override
    protected void readComponentData(NBTTagCompound tag) {
        if (!tag.hasKey(NBT_MATERIAL, Constants.NBT.TAG_STRING)) {
            throw new IllegalArgumentException("Frag component is missing its material key");
        }
        String parsedMaterialKey = tag.getString(NBT_MATERIAL);
        if (parsedMaterialKey.isEmpty()) {
            throw new IllegalArgumentException("Frag component material key must not be empty");
        }
        try {
            new ResourceLocation(parsedMaterialKey);
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid frag material key '" + parsedMaterialKey + "'", e);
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
                    "Frag material '" + materialKey + "' is not registered");
            return;
        }
        DensityProperty density = SuSyMaterialProperties.getDensity(material);
        if (density == null) {
            context.error(DIAGNOSTIC_MISSING_DENSITY,
                    "Frag material '" + materialKey + "' has no density property");
        } else if (!Double.isFinite(density.getDensity()) || density.getDensity() <= 0.0D) {
            context.error(DIAGNOSTIC_INVALID_DENSITY,
                    "Frag material '" + materialKey + "' has an invalid density");
        }
    }

    private Material requireMaterial() {
        if (material == null) {
            throw new IllegalStateException("Frag material '" + materialKey + "' is not registered");
        }
        return material;
    }

    private static String requireNonEmpty(String value) {
        Objects.requireNonNull(value, "Frag material key must not be null");
        if (value.isEmpty()) {
            throw new IllegalArgumentException("Frag material key must not be empty");
        }
        return value;
    }

    @Override
    public String toString() {
        return "FragComponent{material=" + materialKey +
                ", volume=" + getVolumeSpec() + "}";
    }

    @Override
    public String getTooltipString(@Nullable PayloadEnvelope envelope) {
        return I18n.format("susy.shell.tooltip.component.frag",
                materialName(this.getMaterial(), this.getMaterialKey()),
                formatResolvedVolume(this, envelope),
                formatResolvedMass(this, envelope));
    }

}
