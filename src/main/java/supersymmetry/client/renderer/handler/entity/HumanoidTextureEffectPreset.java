package supersymmetry.client.renderer.handler.entity;

import java.util.Objects;

import net.minecraft.util.ResourceLocation;

/**
 * Immutable, validated humanoid texture effect preset.
 * A preset describes one overlay pass: its texture, blending mode and timing curve. Effect progress is computed from
 * elapsed ticks using linear start delay, fade-in, hold and fade-out phases.
 */
public final class HumanoidTextureEffectPreset {

    /** Hold duration value meaning the effect stays at maximum alpha indefinitely. */
    public static final int HOLD_FOREVER = -1;

    /** Overlay texture drawn by this effect. */
    private final ResourceLocation texture;

    /** Blending mode of the effect. */
    private final HumanoidTextureEffectMode mode;

    /** Ticks before the effect starts fading in. */
    private final int startDelayTicks;

    /** Ticks the effect takes to fade from zero to maximum alpha. */
    private final int fadeInTicks;

    /** Ticks the effect holds at maximum alpha, or {@link #HOLD_FOREVER}. */
    private final int holdTicks;

    /** Ticks the effect takes to fade from maximum alpha back to zero. */
    private final int fadeOutTicks;

    /** Peak effect weight in the range {@code (0, 1]}. */
    private final float maxAlpha;

    /**
     * Creates a validated texture effect preset.
     *
     * @param texture         the overlay texture
     * @param mode            the blending mode
     * @param startDelayTicks ticks before the effect starts fading in
     * @param fadeInTicks     ticks used to fade in
     * @param holdTicks       ticks held at maximum alpha, or {@link #HOLD_FOREVER}
     * @param fadeOutTicks    ticks used to fade out
     * @param maxAlpha        peak effect weight in the range {@code (0, 1]}
     */
    public HumanoidTextureEffectPreset(ResourceLocation texture, HumanoidTextureEffectMode mode, int startDelayTicks,
                                       int fadeInTicks, int holdTicks, int fadeOutTicks, float maxAlpha) {
        this.texture = Objects.requireNonNull(texture, "texture");
        this.mode = Objects.requireNonNull(mode, "mode");
        if (startDelayTicks < 0) {
            throw new IllegalArgumentException("startDelayTicks must not be negative");
        }
        if (fadeInTicks < 0) {
            throw new IllegalArgumentException("fadeInTicks must not be negative");
        }
        if (holdTicks < HOLD_FOREVER) {
            throw new IllegalArgumentException("holdTicks must be -1 or non-negative");
        }
        if (fadeOutTicks < 0) {
            throw new IllegalArgumentException("fadeOutTicks must not be negative");
        }
        if (!Float.isFinite(maxAlpha) || maxAlpha <= 0.0F || maxAlpha > 1.0F) {
            throw new IllegalArgumentException("maxAlpha must be in the range (0, 1]");
        }
        this.startDelayTicks = startDelayTicks;
        this.fadeInTicks = fadeInTicks;
        this.holdTicks = holdTicks;
        this.fadeOutTicks = fadeOutTicks;
        this.maxAlpha = maxAlpha;
    }

    /**
     * Returns the overlay texture drawn by this effect.
     *
     * @return the overlay texture location
     */
    public ResourceLocation getTexture() {
        return this.texture;
    }

    /**
     * Returns the blending mode of the effect.
     *
     * @return the blending mode
     */
    public HumanoidTextureEffectMode getMode() {
        return this.mode;
    }

    /**
     * Returns the number of ticks before the effect starts fading in.
     *
     * @return the start delay in ticks
     */
    public int getStartDelayTicks() {
        return this.startDelayTicks;
    }

    /**
     * Returns the number of ticks the effect takes to fade in.
     *
     * @return the fade-in duration in ticks
     */
    public int getFadeInTicks() {
        return this.fadeInTicks;
    }

    /**
     * Returns the number of ticks the effect holds at maximum alpha, or {@link #HOLD_FOREVER}.
     *
     * @return the hold duration in ticks, or {@link #HOLD_FOREVER}
     */
    public int getHoldTicks() {
        return this.holdTicks;
    }

    /**
     * Returns the number of ticks the effect takes to fade out.
     *
     * @return the fade-out duration in ticks
     */
    public int getFadeOutTicks() {
        return this.fadeOutTicks;
    }

    /**
     * Returns the peak effect weight.
     *
     * @return the maximum alpha in the range {@code (0, 1]}
     */
    public float getMaxAlpha() {
        return this.maxAlpha;
    }

    /**
     * Computes the effect weight at the given elapsed time.
     * The returned weight is in the range {@code [0, maxAlpha]} and is zero after a finite timeline has finished.
     *
     * @param elapsedTicks the elapsed effect time in ticks, including partial ticks
     * @return the current effect weight
     */
    public float computeAlpha(float elapsedTicks) {
        float elapsed = Math.max(0.0F, elapsedTicks);
        if (elapsed < this.startDelayTicks) {
            return 0.0F;
        }
        float local = elapsed - this.startDelayTicks;
        if (this.fadeInTicks > 0) {
            if (local < this.fadeInTicks) {
                return this.maxAlpha * (local / this.fadeInTicks);
            }
            local -= this.fadeInTicks;
        }
        if (this.holdTicks == HOLD_FOREVER) {
            return this.maxAlpha;
        }
        if (local < this.holdTicks) {
            return this.maxAlpha;
        }
        local -= this.holdTicks;
        if (this.fadeOutTicks > 0 && local < this.fadeOutTicks) {
            return this.maxAlpha * (1.0F - local / this.fadeOutTicks);
        }
        return 0.0F;
    }
}
