package supersymmetry.api.warfare.payload;

import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

/**
 * A registered payload cavity size.
 * <p>
 * An envelope defines the fixed cavity volume available to a payload, such as the internal cavity
 * of a shell. Components may fill up to that volume; any remainder is void. The casing and
 * delivery hardware sit outside this volume. Envelopes are immutable value objects identified by
 * a stable registry name.
 */
public final class PayloadEnvelope {

    private final ResourceLocation id;
    private final double volumeCubicMetres;

    /**
     * Creates an envelope definition. Registration is handled separately by
     * {@link PayloadEnvelopeRegistry}.
     *
     * @param id                stable envelope identifier
     * @param volumeCubicMetres fixed cavity volume in cubic metres; must be finite and positive
     * @throws NullPointerException     if {@code id} is {@code null}
     * @throws IllegalArgumentException if the volume is not finite or is not positive
     */
    public PayloadEnvelope(ResourceLocation id, double volumeCubicMetres) {
        this.id = Objects.requireNonNull(id, "Payload envelope id must not be null");
        if (!Double.isFinite(volumeCubicMetres) || volumeCubicMetres <= 0.0D) {
            throw new IllegalArgumentException("Payload envelope volume must be finite and positive, got " +
                    volumeCubicMetres);
        }
        this.volumeCubicMetres = volumeCubicMetres;
    }

    /**
     * @return the stable identifier of this envelope
     */
    public ResourceLocation getId() {
        return id;
    }

    /**
     * @return the fixed cavity volume of this envelope in cubic metres
     */
    public double getVolumeCubicMetres() {
        return volumeCubicMetres;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (!(o instanceof PayloadEnvelope that)) return false;
        return Double.compare(that.volumeCubicMetres, volumeCubicMetres) == 0 && id.equals(that.id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, volumeCubicMetres);
    }

    @Override
    public String toString() {
        return "PayloadEnvelope{id=" + id + ", volume=" + volumeCubicMetres + " m^3}";
    }
}
