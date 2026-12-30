package supersymmetry.common.sound;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.NetworkRegistry.TargetPoint;

import gregtech.api.GregTechAPI;
import supersymmetry.api.sound.SoundAtmosphere;
import supersymmetry.api.sound.SoundAtmospheres;
import supersymmetry.api.sound.SoundProfile;
import supersymmetry.api.sound.SoundProfiles;
import supersymmetry.common.network.SPacketSoundEmission;

/**
 * Server-side sound emission buffer. Callers only provide a world position, a profile and a
 * loudness scale. Buffering, coalescing and packet broadcasting happen here.
 */
public final class SoundPropagation {

    static final double COALESCE_RADIUS = 32.0D;
    static final int MAX_EMISSIONS_PER_DIMENSION = 32;
    static final double RANGE_MARGIN = 64.0D;

    private static final List<SoundEmission> PENDING = new ArrayList<>();

    private SoundPropagation() {}

    public static void emit(World world, Vec3d position, SoundProfile profile, double loudnessScale) {
        if (world == null || world.isRemote || position == null || profile == null) {
            return;
        }
        if (SoundProfiles.get(profile.id()) == null) {
            return;
        }
        if (!isPositiveFinite(loudnessScale) || !isFinite(position.x) || !isFinite(position.y) ||
                !isFinite(position.z)) {
            return;
        }

        int dimension = world.provider.getDimension();
        SoundAtmosphere atmosphere = SoundAtmospheres.get(dimension);
        if (atmosphere.silent()) {
            return;
        }

        PENDING.add(new SoundEmission(
                dimension,
                profile,
                position.x,
                position.y,
                position.z,
                loudnessScale));
    }

    /**
     * Flushes the buffered emissions for the current server tick. Emissions are grouped by
     * dimension, coalesced, capped per dimension, and broadcast to nearby players.
     */
    public static void tickServer() {
        if (PENDING.isEmpty()) {
            return;
        }

        List<SoundEmission> emissions = new ArrayList<>(PENDING);
        PENDING.clear();

        Map<Integer, List<SoundEmission>> byDimension = new LinkedHashMap<>();
        for (SoundEmission emission : emissions) {
            byDimension.computeIfAbsent(emission.dimension(), ignored -> new ArrayList<>()).add(emission);
        }

        for (List<SoundEmission> dimensionEmissions : byDimension.values()) {
            List<SoundEmission> coalesced = limitPerDimension(coalesce(dimensionEmissions));
            for (SoundEmission emission : coalesced) {
                broadcast(emission);
            }
        }
    }

    /**
     * Coalesces emissions belonging to the same profile that lie within {@link #COALESCE_RADIUS}
     * blocks of each other. Merged emissions use a loudness-weighted average position and combined
     * loudness. Emissions from different dimensions or profiles are never merged.
     *
     * @param emissions
     *                  emissions to coalesce
     * @return a new list of coalesced emissions
     */
    static List<SoundEmission> coalesce(List<SoundEmission> emissions) {
        List<SoundEmission> result = new ArrayList<>();
        double radiusSquared = COALESCE_RADIUS * COALESCE_RADIUS;

        for (SoundEmission emission : emissions) {
            int match = -1;
            for (int i = 0; i < result.size(); i++) {
                SoundEmission existing = result.get(i);
                if (existing.dimension() == emission.dimension() &&
                        existing.profile().id().equals(emission.profile().id()) &&
                        existing.squaredDistanceTo(emission) <= radiusSquared) {
                    match = i;
                    break;
                }
            }

            if (match >= 0) {
                result.set(match, result.get(match).merge(emission));
            } else {
                result.add(emission);
            }
        }

        return result;
    }

    static List<SoundEmission> limitPerDimension(List<SoundEmission> emissions) {
        if (emissions.size() <= MAX_EMISSIONS_PER_DIMENSION) {
            return emissions;
        }

        emissions.sort(Comparator.comparingDouble(SoundEmission::loudness).reversed());
        return new ArrayList<>(emissions.subList(0, MAX_EMISSIONS_PER_DIMENSION));
    }

    private static void broadcast(SoundEmission emission) {
        SPacketSoundEmission packet = new SPacketSoundEmission(
                emission.dimension(),
                emission.profile().id(),
                emission.x(),
                emission.y(),
                emission.z(),
                emission.loudness());
        double range = emission.profile().maxRange() + RANGE_MARGIN;
        GregTechAPI.networkHandler.sendToAllAround(packet,
                new TargetPoint(emission.dimension(), emission.x(), emission.y(), emission.z(), range));
    }

    private static boolean isPositiveFinite(double value) {
        return isFinite(value) && value > 0.0D;
    }

    private static boolean isFinite(double value) {
        return Double.isFinite(value);
    }
}
