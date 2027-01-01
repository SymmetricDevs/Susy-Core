package supersymmetry.api.warfare.payload;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Collects diagnostics while a payload and its components are validated.
 * <p>
 * A context is created per validation run and is not shared between runs. While a component is
 * being validated, diagnostics reported without an explicit component index are attributed to that
 * component.
 */
public final class PayloadValidationContext {

    private final List<PayloadDiagnostic> diagnostics = new ArrayList<>();
    private int currentComponentIndex = PayloadDiagnostic.NO_COMPONENT;

    /**
     * Validates a component at the given index, attributing diagnostics reported through the
     * short-form helpers to that index.
     *
     * @param componentIndex zero-based index of the component in the payload's ordered list
     * @param component      component to validate
     * @throws IllegalArgumentException if {@code componentIndex} is negative
     * @throws NullPointerException     if {@code component} is {@code null}
     */
    public void validateComponent(int componentIndex, PayloadComponent component) {
        if (componentIndex < 0) {
            throw new IllegalArgumentException("Component index must be non-negative, got " + componentIndex);
        }
        Objects.requireNonNull(component, "Payload component must not be null");
        int previousIndex = currentComponentIndex;
        currentComponentIndex = componentIndex;
        try {
            component.validate(this);
        } finally {
            currentComponentIndex = previousIndex;
        }
    }

    /**
     * Adds an existing diagnostic to this context.
     *
     * @param diagnostic diagnostic to add
     * @throws NullPointerException if {@code diagnostic} is {@code null}
     */
    public void report(PayloadDiagnostic diagnostic) {
        diagnostics.add(Objects.requireNonNull(diagnostic, "Payload diagnostic must not be null"));
    }

    /**
     * Reports an error attributed to the component currently being validated, or to the payload as
     * a whole when no component is active.
     *
     * @param code    stable diagnostic code
     * @param message human-readable explanation
     */
    public void error(String code, String message) {
        error(code, currentComponentIndex, message);
    }

    /**
     * Reports an error attributed to a specific component, or to the payload when
     * {@code componentIndex} is {@link PayloadDiagnostic#NO_COMPONENT}.
     *
     * @param code           stable diagnostic code
     * @param componentIndex zero-based component index, or {@link PayloadDiagnostic#NO_COMPONENT}
     * @param message        human-readable explanation
     */
    public void error(String code, int componentIndex, String message) {
        report(PayloadDiagnostic.error(code, componentIndex, message));
    }

    /**
     * Reports a warning attributed to the component currently being validated, or to the payload as
     * a whole when no component is active.
     *
     * @param code    stable diagnostic code
     * @param message human-readable explanation
     */
    public void warning(String code, String message) {
        warning(code, currentComponentIndex, message);
    }

    /**
     * Reports a warning attributed to a specific component, or to the payload when
     * {@code componentIndex} is {@link PayloadDiagnostic#NO_COMPONENT}.
     *
     * @param code           stable diagnostic code
     * @param componentIndex zero-based component index, or {@link PayloadDiagnostic#NO_COMPONENT}
     * @param message        human-readable explanation
     */
    public void warning(String code, int componentIndex, String message) {
        report(PayloadDiagnostic.warning(code, componentIndex, message));
    }

    /**
     * Reports an informational diagnostic attributed to the component currently being validated, or
     * to the payload as a whole when no component is active.
     *
     * @param code    stable diagnostic code
     * @param message human-readable explanation
     */
    public void info(String code, String message) {
        info(code, currentComponentIndex, message);
    }

    /**
     * Reports an informational diagnostic attributed to a specific component, or to the payload when
     * {@code componentIndex} is {@link PayloadDiagnostic#NO_COMPONENT}.
     *
     * @param code           stable diagnostic code
     * @param componentIndex zero-based component index, or {@link PayloadDiagnostic#NO_COMPONENT}
     * @param message        human-readable explanation
     */
    public void info(String code, int componentIndex, String message) {
        report(PayloadDiagnostic.info(code, componentIndex, message));
    }

    /**
     * @return the component index currently being validated, or
     *         {@link PayloadDiagnostic#NO_COMPONENT} when none is active
     */
    public int getCurrentComponentIndex() {
        return currentComponentIndex;
    }

    /**
     * @return an unmodifiable snapshot of all diagnostics reported so far, in report order
     */
    public List<PayloadDiagnostic> getDiagnostics() {
        return Collections.unmodifiableList(new ArrayList<>(diagnostics));
    }

    /**
     * @return {@code true} if at least one diagnostic has been reported
     */
    public boolean hasDiagnostics() {
        return !diagnostics.isEmpty();
    }

    /**
     * @return {@code true} if at least one reported diagnostic has error severity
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
     * @return the number of diagnostics reported so far
     */
    public int size() {
        return diagnostics.size();
    }
}
