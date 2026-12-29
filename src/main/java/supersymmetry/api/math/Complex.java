package supersymmetry.api.math;

import org.jspecify.annotations.NonNull;

/**
 * Represents a complex number, because we need complex numbers now.
 *
 * @param real
 * @param imaginary
 */
public record Complex(double real, double imaginary) {

    public Complex add(Complex other) {
        return new Complex(real + other.real, imaginary + other.imaginary);
    }

    public Complex multiply(Complex other) {
        return new Complex(
                real * other.real - imaginary * other.imaginary,
                real * other.imaginary + imaginary * other.real);
    }

    public Complex divide(Complex other) {
        return new Complex(
                (this.real * other.real + this.imaginary * other.imaginary) / magSq(),
                (this.imaginary * other.real - this.real * other.imaginary) / magSq());
    }

    public double phase() {
        return Math.atan2(imaginary, real);
    }

    public Complex conjugate() {
        return new Complex(this.real, -this.imaginary);
    }

    public double magSq() {
        return real * real + imaginary * imaginary;
    }

    public double mag() {
        return Math.sqrt(this.magSq());
    }

    @Override
    public @NonNull String toString() {
        return real + (imaginary < 0 ? " - " : " + ") + Math.abs(imaginary) + "i";
    }
}
