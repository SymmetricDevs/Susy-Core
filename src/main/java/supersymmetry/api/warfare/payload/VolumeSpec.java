package supersymmetry.api.warfare.payload;

import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.Nullable;

/**
 * Describes how much volume a payload component occupies.
 * <p>
 * A spec is either an absolute volume in cubic metres or a fraction of the selected
 * {@link PayloadEnvelope}. Fractions always refer to the envelope's fixed cavity volume and never
 * to the sum of the components, so an underfilled envelope leaves void rather than rescaling its
 * contents. Instances are immutable and validated on creation.
 */
public final class VolumeSpec {

    /** NBT key holding the {@link Mode} name. */
    public static final String NBT_MODE = "mode";
    /** NBT key holding the mode-dependent raw value. */
    public static final String NBT_VALUE = "value";

    /**
     * The way a volume spec produces an occupied volume.
     */
    public enum Mode {
        /** The spec's value is an absolute volume in cubic metres. */
        FIXED_CUBIC_METRES,
        /** The spec's value is a fraction of the selected envelope's cavity volume. */
        FRACTION_OF_ENVELOPE
    }

    private final Mode mode;
    private final double value;

    private VolumeSpec(Mode mode, double value) {
        this.mode = mode;
        this.value = value;
    }

    /**
     * Creates a fixed-volume spec
     *
     * @param cubicMetres occupied volume in cubic metres; must be finite and non-negative
     * @return a fixed-volume spec
     * @throws IllegalArgumentException if the volume is not finite or is negative
     */
    public static VolumeSpec fixedCubicMetres(double cubicMetres) {
        if (!Double.isFinite(cubicMetres) || cubicMetres < 0.0D) {
            throw new IllegalArgumentException("Fixed component volume must be finite and non-negative, got " +
                    cubicMetres);
        }
        return new VolumeSpec(Mode.FIXED_CUBIC_METRES, cubicMetres);
    }

    /**
     * Creates a spec that takes a fraction of the payload's envelope volume.
     *
     * @param fraction share of the envelope volume; must be finite and in {@code (0, 1]}
     * @return an envelope-fraction spec
     * @throws IllegalArgumentException if the fraction is not finite or is outside {@code (0, 1]}
     */
    public static VolumeSpec fractionOfEnvelope(double fraction) {
        if (!Double.isFinite(fraction) || fraction <= 0.0D || fraction > 1.0D) {
            throw new IllegalArgumentException("Component volume fraction must be finite and in (0, 1], got " +
                    fraction);
        }
        return new VolumeSpec(Mode.FRACTION_OF_ENVELOPE, fraction);
    }

    /**
     * @return how this spec calculates its occupied volume
     */
    public Mode getMode() {
        return mode;
    }

    /**
     * Returns the mode-dependent raw value. For {@link Mode#FIXED_CUBIC_METRES} this is a volume in
     * cubic metres; for {@link Mode#FRACTION_OF_ENVELOPE} it is a dimensionless fraction.
     *
     * @return the raw value of this spec
     */
    public double getValue() {
        return value;
    }

    /**
     * @return {@code true} when this spec cannot be resolved without a payload envelope
     */
    public boolean requiresEnvelope() {
        return mode == Mode.FRACTION_OF_ENVELOPE;
    }

    /**
     * Resolves this spec to an occupied volume in cubic metres. A fixed spec ignores the envelope;
     * a fractional spec multiplies its fraction by the envelope's fixed cavity volume.
     *
     * @param envelope selected payload envelope, or {@code null} when the payload has none
     * @return the resolved occupied volume in cubic metres
     * @throws IllegalStateException if this is a fractional spec and no envelope was supplied
     */
    public double resolveCubicMetres(@Nullable PayloadEnvelope envelope) {
        if (mode == Mode.FIXED_CUBIC_METRES) {
            return value;
        }
        if (envelope == null) {
            throw new IllegalStateException("A fractional component volume requires a payload envelope");
        }
        return value * envelope.getVolumeCubicMetres();
    }

    /**
     * Serializes this spec to a new NBT compound.
     *
     * @return NBT holding the mode name and raw value
     */
    public NBTTagCompound writeToNbt() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString(NBT_MODE, mode.name());
        tag.setDouble(NBT_VALUE, value);
        return tag;
    }

    /**
     * Reads a spec previously written by {@link #writeToNbt()}.
     *
     * @param tag NBT holding the mode name and raw value
     * @return the deserialized spec
     * @throws NullPointerException     if {@code tag} is {@code null}
     * @throws IllegalArgumentException if the mode or value is missing or invalid
     */
    public static VolumeSpec readFromNbt(NBTTagCompound tag) {
        Objects.requireNonNull(tag, "Volume spec NBT must not be null");
        if (!tag.hasKey(NBT_MODE, Constants.NBT.TAG_STRING)) {
            throw new IllegalArgumentException("Volume spec NBT is missing its mode");
        }
        if (!tag.hasKey(NBT_VALUE, Constants.NBT.TAG_DOUBLE)) {
            throw new IllegalArgumentException("Volume spec NBT is missing its value");
        }
        String modeName = tag.getString(NBT_MODE);
        Mode mode;
        try {
            mode = Mode.valueOf(modeName);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Unknown volume spec mode '" + modeName + "'", e);
        }
        double value = tag.getDouble(NBT_VALUE);
        return switch (mode) {
            case FIXED_CUBIC_METRES -> fixedCubicMetres(value);
            case FRACTION_OF_ENVELOPE -> fractionOfEnvelope(value);
        };
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (!(o instanceof VolumeSpec that)) return false;
        return Double.compare(that.value, value) == 0 && mode == that.mode;
    }

    @Override
    public int hashCode() {
        return Objects.hash(mode, value);
    }

    @Override
    public String toString() {
        if (mode == Mode.FIXED_CUBIC_METRES) {
            return "VolumeSpec{fixed=" + value + " m^3}";
        }
        return "VolumeSpec{fraction=" + value + " of envelope}";
    }
}
