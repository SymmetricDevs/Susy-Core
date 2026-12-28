package supersymmetry.api.warfare.payload;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * An immutable diagnostic emitted while validating, loading, or deriving a payload.
 * <p>
 * Diagnostics carry a stable machine-readable code, a human-readable message, a severity, and
 * optionally the index of the offending component in the payload's ordered component list.
 */
public final class PayloadDiagnostic {

    /** Component index used for diagnostics that concern the payload as a whole. */
    public static final int NO_COMPONENT = -1;

    private final PayloadDiagnosticSeverity severity;
    private final String code;
    private final String message;
    private final int componentIndex;

    private PayloadDiagnostic(PayloadDiagnosticSeverity severity, String code, int componentIndex, String message) {
        this.severity = Objects.requireNonNull(severity, "Diagnostic severity must not be null");
        this.code = requireNonEmpty(code, "Diagnostic code");
        this.message = requireNonEmpty(message, "Diagnostic message");
        if (componentIndex < NO_COMPONENT) {
            throw new IllegalArgumentException("Component index must be -1 or greater, got " + componentIndex);
        }
        this.componentIndex = componentIndex;
    }

    /**
     * Creates a payload-level error diagnostic.
     *
     * @param code    stable diagnostic code
     * @param message human-readable explanation
     * @return the diagnostic
     */
    public static PayloadDiagnostic error(String code, String message) {
        return error(code, NO_COMPONENT, message);
    }

    /**
     * Creates a component-level error diagnostic.
     *
     * @param code           stable diagnostic code
     * @param componentIndex zero-based index of the offending component
     * @param message        human-readable explanation
     * @return the diagnostic
     */
    public static PayloadDiagnostic error(String code, int componentIndex, String message) {
        return new PayloadDiagnostic(PayloadDiagnosticSeverity.ERROR, code, componentIndex, message);
    }

    /**
     * Creates a payload-level warning diagnostic.
     *
     * @param code    stable diagnostic code
     * @param message human-readable explanation
     * @return the diagnostic
     */
    public static PayloadDiagnostic warning(String code, String message) {
        return warning(code, NO_COMPONENT, message);
    }

    /**
     * Creates a component-level warning diagnostic.
     *
     * @param code           stable diagnostic code
     * @param componentIndex zero-based index of the offending component
     * @param message        human-readable explanation
     * @return the diagnostic
     */
    public static PayloadDiagnostic warning(String code, int componentIndex, String message) {
        return new PayloadDiagnostic(PayloadDiagnosticSeverity.WARNING, code, componentIndex, message);
    }

    /**
     * Creates a payload-level informational diagnostic.
     *
     * @param code    stable diagnostic code
     * @param message human-readable explanation
     * @return the diagnostic
     */
    public static PayloadDiagnostic info(String code, String message) {
        return info(code, NO_COMPONENT, message);
    }

    /**
     * Creates a component-level informational diagnostic.
     *
     * @param code           stable diagnostic code
     * @param componentIndex zero-based index of the offending component
     * @param message        human-readable explanation
     * @return the diagnostic
     */
    public static PayloadDiagnostic info(String code, int componentIndex, String message) {
        return new PayloadDiagnostic(PayloadDiagnosticSeverity.INFO, code, componentIndex, message);
    }

    private static String requireNonEmpty(String value, String description) {
        Objects.requireNonNull(value, description + " must not be null");
        if (value.isEmpty()) {
            throw new IllegalArgumentException(description + " must not be empty");
        }
        return value;
    }

    /**
     * @return the severity of this diagnostic
     */
    public PayloadDiagnosticSeverity getSeverity() {
        return severity;
    }

    /**
     * @return the stable machine-readable diagnostic code
     */
    public String getCode() {
        return code;
    }

    /**
     * @return the human-readable explanation
     */
    public String getMessage() {
        return message;
    }

    /**
     * @return the zero-based component index, or {@link #NO_COMPONENT} for payload-level diagnostics
     */
    public int getComponentIndex() {
        return componentIndex;
    }

    /**
     * @return {@code true} if this diagnostic concerns a specific component
     */
    public boolean hasComponent() {
        return componentIndex != NO_COMPONENT;
    }

    /**
     * @return {@code true} if this diagnostic has {@link PayloadDiagnosticSeverity#ERROR} severity
     */
    public boolean isError() {
        return severity == PayloadDiagnosticSeverity.ERROR;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (!(o instanceof PayloadDiagnostic that)) return false;
        return componentIndex == that.componentIndex && severity == that.severity && code.equals(that.code) &&
                message.equals(that.message);
    }

    @Override
    public int hashCode() {
        return Objects.hash(severity, code, message, componentIndex);
    }

    @Override
    public String toString() {
        String location = hasComponent() ? " @component[" + componentIndex + "]" : "";
        return severity + location + " " + code + ": " + message;
    }
}
