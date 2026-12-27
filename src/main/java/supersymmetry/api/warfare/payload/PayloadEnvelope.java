package supersymmetry.api.warfare.payload;

import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.Nullable;

import gregtech.api.items.metaitem.MetaItem.MetaValueItem;

/**
 * A registered payload cavity size class.
 * <p>
 * An envelope defines the fixed cavity volume available to a payload, such as the internal cavity
 * of a shell. Components may fill up to that volume; any remainder is void. The casing and
 * delivery hardware sit outside this volume. Each envelope belongs to a {@link PayloadEnvelopeType}
 * and is identified by a stable registry name. Its cavity volume, casing plate cost, fractional
 * component item multiplier and casing wall volume are derived from the type's reference values
 * and this envelope's size-class value.
 */
public final class PayloadEnvelope {

    private final ResourceLocation id;
    private final PayloadEnvelopeType type;
    private final double sizeClassValue;
    private final double volumeCubicMetres;
    private final double casingWallVolumeCubicMetres;
    private final int casingPlateCount;
    private final int fractionalComponentItemMultiplier;
    private final String name;
    private final MetaValueItem metaItem;

    /**
     * Creates an envelope definition. Registration is handled separately by
     * {@link PayloadEnvelopeRegistry}.
     *
     * @param id             stable envelope identifier
     * @param type           envelope type supplying the reference values and scaling rules
     * @param sizeClassValue size-class value in the type's own unit; must be finite and not below
     *                       the type's reference size-class value
     * @throws NullPointerException     if {@code id} or {@code type} is {@code null}
     * @throws IllegalArgumentException if the size-class value is invalid, below the type's
     *                                  reference value, or produces an out-of-range derived value
     */
    public PayloadEnvelope(ResourceLocation id, PayloadEnvelopeType type, double sizeClassValue, String name,
                           MetaValueItem metaItem) {
        this.id = Objects.requireNonNull(id, "Payload envelope id must not be null");
        this.type = Objects.requireNonNull(type, "Payload envelope type must not be null");
        if (!Double.isFinite(sizeClassValue) || sizeClassValue <= 0.0D) {
            throw new IllegalArgumentException("Payload envelope size class value must be finite and positive, got " +
                    sizeClassValue);
        }
        if (sizeClassValue < type.getReferenceSizeClassValue()) {
            throw new IllegalArgumentException("Payload envelope size class value " + sizeClassValue +
                    " must be at least the reference size class value " + type.getReferenceSizeClassValue() +
                    " of envelope type '" + type.getId() + "'");
        }
        this.sizeClassValue = sizeClassValue;
        this.volumeCubicMetres = type.cavityVolumeForSizeClass(sizeClassValue);
        this.casingWallVolumeCubicMetres = type.casingWallVolumeForCavity(volumeCubicMetres);
        this.casingPlateCount = type.casingPlateCountForSizeClass(sizeClassValue);
        this.fractionalComponentItemMultiplier = type.fractionalComponentItemMultiplierForSizeClass(sizeClassValue);
        this.name = name;
        this.metaItem = metaItem;
    }

    /**
     * @return the stable identifier of this envelope
     */
    public ResourceLocation getId() {
        return id;
    }

    /**
     * @return the envelope type this size class belongs to
     */
    public PayloadEnvelopeType getType() {
        return type;
    }

    /**
     * @return the size-class value in the type's own size unit
     */
    public double getSizeClassValue() {
        return sizeClassValue;
    }

    /**
     * @return the fixed cavity volume of this envelope in cubic metres
     */
    public double getVolumeCubicMetres() {
        return volumeCubicMetres;
    }

    /**
     * @return the casing wall volume in cubic metres, used only for casing mass and never added to
     *         the payload envelope volume
     */
    public double getCasingWallVolumeCubicMetres() {
        return casingWallVolumeCubicMetres;
    }

    /**
     * @return the number of casing plates required for one munition of this envelope
     */
    public int getCasingPlateCount() {
        return casingPlateCount;
    }

    /**
     * @return the number of items consumed per fractional-volume component in this envelope
     */
    public int getFractionalComponentItemMultiplier() {
        return fractionalComponentItemMultiplier;
    }

    @NotNull public String getName() {
        return this.name;
    }

    @NotNull public MetaValueItem getMetaitem() {
        return this.metaItem;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (!(o instanceof PayloadEnvelope that)) return false;
        return Double.compare(that.sizeClassValue, sizeClassValue) == 0 &&
                Double.compare(that.volumeCubicMetres, volumeCubicMetres) == 0 &&
                Double.compare(that.casingWallVolumeCubicMetres, casingWallVolumeCubicMetres) == 0 &&
                casingPlateCount == that.casingPlateCount &&
                fractionalComponentItemMultiplier == that.fractionalComponentItemMultiplier &&
                id.equals(that.id) &&
                type.equals(that.type);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, type, sizeClassValue, volumeCubicMetres, casingWallVolumeCubicMetres,
                casingPlateCount, fractionalComponentItemMultiplier);
    }

    @Override
    public String toString() {
        return "PayloadEnvelope{id=" + id +
                ", type=" + type.getId() +
                ", sizeClassValue=" + sizeClassValue +
                ", volume=" + volumeCubicMetres + " m^3" +
                ", casingWallVolume=" + casingWallVolumeCubicMetres + " m^3" +
                ", casingPlates=" + casingPlateCount +
                ", fractionalItemMultiplier=" + fractionalComponentItemMultiplier + "}";
    }
}
