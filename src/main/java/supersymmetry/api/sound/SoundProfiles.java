package supersymmetry.api.sound;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;

import org.jetbrains.annotations.Nullable;

import supersymmetry.Supersymmetry;

/**
 * Registry of all propagated sound profiles. Must be initialised after
 * {@link SusySounds#registerSounds()} on both the client and the server.
 */
public final class SoundProfiles {

    public static final ResourceLocation ARTILLERY_SHOT_ID = new ResourceLocation(Supersymmetry.MODID,
            "artillery_shot");
    public static final ResourceLocation ARTILLERY_IMPACT_ID = new ResourceLocation(Supersymmetry.MODID,
            "artillery_impact");

    private static final Map<ResourceLocation, SoundProfile> PROFILES = new LinkedHashMap<>();

    public static SoundProfile ARTILLERY_SHOT;
    public static SoundProfile ARTILLERY_IMPACT;

    private SoundProfiles() {}

    public static void init() {
        if (!PROFILES.isEmpty()) {
            return;
        }

        ARTILLERY_SHOT = register(new SoundProfile(
                ARTILLERY_SHOT_ID,
                SusySounds.ARTILLERY_SHOT_NEAR,
                SusySounds.ARTILLERY_SHOT_FAR,
                SoundCategory.BLOCKS,
                1.0F,
                1.5D,
                2048.0D,
                0.0D,
                1));
        ARTILLERY_IMPACT = register(new SoundProfile(
                ARTILLERY_IMPACT_ID,
                SusySounds.ARTILLERY_IMPACT_NEAR,
                SusySounds.ARTILLERY_IMPACT_FAR,
                SoundCategory.BLOCKS,
                1.0F,
                1.25D,
                8192.0D,
                0.0D,
                2));
    }

    public static @Nullable SoundProfile get(@Nullable ResourceLocation id) {
        return id == null ? null : PROFILES.get(id);
    }

    public static Collection<SoundProfile> getAll() {
        return Collections.unmodifiableCollection(PROFILES.values());
    }

    private static SoundProfile register(SoundProfile profile) {
        if (PROFILES.putIfAbsent(profile.id(), profile) != null) {
            throw new IllegalStateException("Duplicate sound profile id: " + profile.id());
        }
        return profile;
    }
}
