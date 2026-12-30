package supersymmetry.api.sound;

import java.util.Objects;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;

/**
 * Describes how a propagated sound is played and attenuated.
 * Each profile references two pre-rendered layers: a near layer with the original sound and a far
 * layer with the high frequencies removed. The client crossfades between them based on distance and
 * the atmosphere's high-frequency absorption.
 *
 * @param id
 *                        stable profile identifier used in network packets
 * @param nearSound
 *                        sound event for the near layer
 * @param farSound
 *                        sound event for the far layer
 * @param category
 *                        sound category, used by Minecraft's volume sliders
 * @param baseLoudness
 *                        base volume multiplier for this sound
 * @param falloffExponent
 *                        exponent applied to the distance falloff
 * @param maxRange
 *                        maximum audible distance in blocks
 * @param minRange
 *                        distance below which the sound is skipped; zero disables this
 * @param priority
 *                        higher values are kept preferentially when limiting active sounds
 */
public record SoundProfile(ResourceLocation id, SoundEvent nearSound, SoundEvent farSound, SoundCategory category,
                           float baseLoudness, double falloffExponent, double maxRange, double minRange,
                           int priority) {

    public SoundProfile {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(nearSound, "nearSound");
        Objects.requireNonNull(farSound, "farSound");
        Objects.requireNonNull(category, "category");
        if (!Float.isFinite(baseLoudness) || baseLoudness <= 0.0F) {
            throw new IllegalArgumentException("baseLoudness must be positive and finite");
        }
        if (!Double.isFinite(falloffExponent) || falloffExponent <= 0.0D) {
            throw new IllegalArgumentException("falloffExponent must be positive and finite");
        }
        if (!Double.isFinite(maxRange) || maxRange <= 0.0D) {
            throw new IllegalArgumentException("maxRange must be positive and finite");
        }
        if (!Double.isFinite(minRange) || minRange < 0.0D || minRange > maxRange) {
            throw new IllegalArgumentException("minRange must be between zero and maxRange");
        }
    }
}
