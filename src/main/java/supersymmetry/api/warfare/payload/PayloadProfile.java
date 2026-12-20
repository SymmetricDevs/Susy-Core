package supersymmetry.api.warfare.payload;

import java.util.List;
import java.util.Objects;

import net.minecraft.util.ResourceLocation;

import org.jspecify.annotations.Nullable;

/**
 * Immutable result of deriving a {@link Payload}.
 * <p>
 * A profile records the resolved volume totals, total component mass, diagnostics, and derived
 * payload kinds. The profile never stores the payload's component instances or any resolved per-component state.
 * Lists are exposed as unmodifiable snapshots and diagnostics keep their component indices.
 */
public final class PayloadProfile {

    private final @Nullable PayloadEnvelope envelope;
    private final double envelopeVolumeCubicMetres;
    private final double occupiedVolumeCubicMetres;
    private final double voidVolumeCubicMetres;
    private final double totalMassKilograms;
    private final List<PayloadDiagnostic> diagnostics;
    private final List<ResourceLocation> kinds;

    /**
     * Creates an immutable payload profile.
     *
     * @param envelope                  selected envelope, or {@code null} when none was selected
     *                                  or resolved
     * @param envelopeVolumeCubicMetres fixed envelope volume in cubic metres, or the sum of fixed
     *                                  component volumes when no envelope is selected; finite and
     *                                  non-negative
     * @param occupiedVolumeCubicMetres resolved total occupied volume in cubic metres; finite and
     *                                  non-negative
     * @param voidVolumeCubicMetres     unfilled envelope volume in cubic metres; finite and
     *                                  non-negative
     * @param totalMassKilograms        total component mass in kilograms; finite and non-negative
     * @param diagnostics               validation and derivation diagnostics
     * @param kinds                     derived payload kind identifiers
     * @throws NullPointerException     if any list is {@code null} or contains a {@code null}
     *                                  element
     * @throws IllegalArgumentException if a volume or mass is not finite or is negative
     */
    public PayloadProfile(@Nullable PayloadEnvelope envelope,
                          double envelopeVolumeCubicMetres,
                          double occupiedVolumeCubicMetres,
                          double voidVolumeCubicMetres,
                          double totalMassKilograms,
                          List<PayloadDiagnostic> diagnostics,
                          List<ResourceLocation> kinds) {
        this.envelope = envelope;
        this.envelopeVolumeCubicMetres = requireFiniteNonNegative(envelopeVolumeCubicMetres,
                "Envelope volume");
        this.occupiedVolumeCubicMetres = requireFiniteNonNegative(occupiedVolumeCubicMetres,
                "Occupied volume");
        this.voidVolumeCubicMetres = requireFiniteNonNegative(voidVolumeCubicMetres, "Void volume");
        this.totalMassKilograms = requireFiniteNonNegative(totalMassKilograms, "Total mass");
        this.diagnostics = List.copyOf(Objects.requireNonNull(diagnostics, "Diagnostics must not be null"));
        this.kinds = List.copyOf(Objects.requireNonNull(kinds, "Payload kinds must not be null"));
    }

    /**
     * @return the resolved selected envelope, or {@code null} when none was selected or resolved
     */
    public @Nullable PayloadEnvelope getEnvelope() {
        return envelope;
    }

    /**
     * @return fixed envelope volume in cubic metres, or the sum of fixed component volumes when
     *         no envelope is selected
     */
    public double getEnvelopeVolumeCubicMetres() {
        return envelopeVolumeCubicMetres;
    }

    /**
     * @return resolved total occupied component volume in cubic metres
     */
    public double getOccupiedVolumeCubicMetres() {
        return occupiedVolumeCubicMetres;
    }

    /**
     * @return unfilled envelope volume in cubic metres; zero when no envelope is selected
     */
    public double getVoidVolumeCubicMetres() {
        return voidVolumeCubicMetres;
    }

    /**
     * @return total component mass in kilograms
     */
    public double getTotalMassKilograms() {
        return totalMassKilograms;
    }

    /**
     * @return an unmodifiable snapshot of diagnostic messages in report order
     */
    public List<PayloadDiagnostic> getDiagnostics() {
        return diagnostics;
    }

    /**
     * @return an unmodifiable snapshot of derived payload kind identifiers in derivation order
     */
    public List<ResourceLocation> getKinds() {
        return kinds;
    }

    /**
     * @return {@code true} if any diagnostic has error severity
     */
    public boolean hasErrors() {
        for (PayloadDiagnostic diagnostic : diagnostics) {
            if (diagnostic.isError()) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return {@code true} if no diagnostic has error severity
     */
    public boolean isValid() {
        return !hasErrors();
    }

    private static double requireFiniteNonNegative(double value, String description) {
        if (!Double.isFinite(value) || value < 0.0D) {
            throw new IllegalArgumentException(description + " must be finite and non-negative, got " + value);
        }
        return value;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (!(o instanceof PayloadProfile that)) return false;
        return Double.compare(that.envelopeVolumeCubicMetres, envelopeVolumeCubicMetres) == 0 &&
                Double.compare(that.occupiedVolumeCubicMetres, occupiedVolumeCubicMetres) == 0 &&
                Double.compare(that.voidVolumeCubicMetres, voidVolumeCubicMetres) == 0 &&
                Double.compare(that.totalMassKilograms, totalMassKilograms) == 0 &&
                Objects.equals(envelope, that.envelope) &&
                diagnostics.equals(that.diagnostics) &&
                kinds.equals(that.kinds);
    }

    @Override
    public int hashCode() {
        return Objects.hash(envelope, envelopeVolumeCubicMetres, occupiedVolumeCubicMetres,
                voidVolumeCubicMetres, totalMassKilograms, diagnostics, kinds);
    }

    @Override
    public String toString() {
        return "PayloadProfile{envelope=" + envelope +
                ", envelopeVolume=" + envelopeVolumeCubicMetres +
                ", occupiedVolume=" + occupiedVolumeCubicMetres +
                ", voidVolume=" + voidVolumeCubicMetres +
                ", totalMassKilograms=" + totalMassKilograms +
                ", diagnostics=" + diagnostics.size() +
                ", kinds=" + kinds + "}";
    }
}
