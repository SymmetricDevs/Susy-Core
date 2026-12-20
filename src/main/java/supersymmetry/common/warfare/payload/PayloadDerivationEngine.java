package supersymmetry.common.warfare.payload;

import java.util.List;
import java.util.Objects;

import supersymmetry.api.warfare.payload.Payload;
import supersymmetry.api.warfare.payload.PayloadComponent;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadProfile;
import supersymmetry.api.warfare.payload.PayloadValidationContext;

/**
 * Resolves a payload assembly into an immutable {@link PayloadProfile}.
 * <p>
 * Derivation validates the payload and its components, resolves each component's volume against
 * the selected envelope, sums occupied volume and component mass, and reports envelope overfill.
 * Components that cannot resolve their volume or mass because of a validation error are skipped
 * for that quantity; their diagnostics remain in the profile.
 */
public final class PayloadDerivationEngine {

    /** Diagnostic code reported when components occupy more than the selected envelope. */
    public static final String DIAGNOSTIC_OCCUPIED_VOLUME_EXCEEDS_ENVELOPE = "occupied_volume_exceeds_envelope";

    private static final double VOLUME_TOLERANCE_FACTOR = 1.0E-9D;

    private PayloadDerivationEngine() {}

    /**
     * Derives the profile for a payload.
     *
     * @param payload payload assembly to derive
     * @return the immutable derived profile
     * @throws NullPointerException if {@code payload} is {@code null}
     */
    public static PayloadProfile derive(Payload payload) {
        Objects.requireNonNull(payload, "Payload must not be null");
        PayloadValidationContext context = new PayloadValidationContext();
        payload.validate(context);

        PayloadEnvelope envelope = payload.getEnvelope();
        double occupiedVolume = 0.0D;
        double totalMass = 0.0D;
        for (PayloadComponent component : payload.getComponents()) {
            double resolvedVolume;
            try {
                resolvedVolume = component.getResolvedVolumeCubicMetres(envelope);
            } catch (IllegalStateException e) {
                // Missing-envelope validation diagnostics are already in the context.
                continue;
            }
            occupiedVolume += resolvedVolume;
            try {
                totalMass += component.getMassKilograms(envelope);
            } catch (IllegalStateException e) {
                // Missing material-property validation diagnostics are already in the context.
            }
        }

        double envelopeVolume;
        double voidVolume;
        if (envelope != null) {
            envelopeVolume = envelope.getVolumeCubicMetres();
            double tolerance = VOLUME_TOLERANCE_FACTOR * Math.max(1.0D, envelopeVolume);
            if (occupiedVolume - envelopeVolume > tolerance) {
                context.error(DIAGNOSTIC_OCCUPIED_VOLUME_EXCEEDS_ENVELOPE,
                        "Payload components occupy " + occupiedVolume +
                                " m^3, exceeding the envelope volume of " + envelopeVolume + " m^3");
                voidVolume = 0.0D;
            } else {
                voidVolume = Math.max(0.0D, envelopeVolume - occupiedVolume);
            }
        } else {
            envelopeVolume = occupiedVolume;
            voidVolume = 0.0D;
        }

        return new PayloadProfile(envelope, envelopeVolume, occupiedVolume, voidVolume, totalMass,
                context.getDiagnostics(), List.of());
    }
}
