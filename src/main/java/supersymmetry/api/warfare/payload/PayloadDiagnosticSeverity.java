package supersymmetry.api.warfare.payload;

/**
 * Severity of a diagnostic produced while assembling, loading, or deriving a payload.
 */
public enum PayloadDiagnosticSeverity {
    /** Informational observation; does not affect validity. */
    INFO,
    /** Suspicious or unusual construction that still produces a usable payload profile. */
    WARNING,
    /** Invalid construction; a payload with an error diagnostic must not be used for delivery. */
    ERROR
}
