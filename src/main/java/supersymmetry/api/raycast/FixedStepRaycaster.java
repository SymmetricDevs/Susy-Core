package supersymmetry.api.raycast;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.raycast.distributions.RayDistribution;

/**
 * Fixed-step ray marcher with cell/sample grouping for explosion-style penetration rules.
 * <p>
 * The marcher visits sample positions at distances {@code 0, stepLength, 2 * stepLength, ...}
 * along a normalized direction. Consecutive samples in the same non-air block cell are grouped
 * into one callback in the default mode, avoiding per-sample world lookups while preserving
 * vanilla-style floor cell rounding. Air cells are skipped and never emitted. Per-sample callback
 * mode is available in {@link FixedStepOptions} for rules whose result depends on power at each
 * individual sample.
 * <p>
 * Power is owned by the callback. The marcher passes the incoming power and uses the callback's
 * returned value as the outgoing power for the next cell or sample. This keeps the kernel generic:
 * callers may implement vanilla resistance decay, hardness-based penetration, Newton penetration
 * depth approximations, or any other per-block rule without changing the kernel. Traversal stops
 * when incoming power is non-positive, a callback returns a non-positive or NaN power, the next
 * sample would exceed {@code maxDistance}, or the sample count reaches {@code maxSamples}.
 * <p>
 * All state is local to a cast, so the class is reentrant and has no shared mutable state. Each
 * cast always caches its current chunk locally for the duration of that cast. Cross-ray caching is
 * opt-in per call via {@link RaycastWorkspace}.
 */
public final class FixedStepRaycaster {

    /** Air state used for out-of-height cells and fast-path air checks. */
    private static final IBlockState AIR_STATE = Blocks.AIR.getDefaultState();

    private FixedStepRaycaster() {}

    /**
     * Marches a fixed-step ray with default options and ray index zero.
     *
     * @param world
     *                     world to traverse
     * @param startX
     *                     ray origin X coordinate
     * @param startY
     *                     ray origin Y coordinate
     * @param startZ
     *                     ray origin Z coordinate
     * @param dirX
     *                     ray direction X component; need not be normalized
     * @param dirY
     *                     ray direction Y component; need not be normalized
     * @param dirZ
     *                     ray direction Z component; need not be normalized
     * @param initialPower
     *                     positive finite starting power/energy
     * @param callback
     *                     non-air cell/sample callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double dirX, double dirY, double dirZ,
                               double initialPower, FixedStepCallback callback) {
        return cast(world, startX, startY, startZ, dirX, dirY, dirZ, initialPower,
                FixedStepOptions.DEFAULT, false, null, 0, callback);
    }

    /**
     * Marches a fixed-step ray with explicit options and ray index zero.
     *
     * @param world
     *                     world to traverse
     * @param startX
     *                     ray origin X coordinate
     * @param startY
     *                     ray origin Y coordinate
     * @param startZ
     *                     ray origin Z coordinate
     * @param dirX
     *                     ray direction X component; need not be normalized
     * @param dirY
     *                     ray direction Y component; need not be normalized
     * @param dirZ
     *                     ray direction Z component; need not be normalized
     * @param initialPower
     *                     positive finite starting power/energy
     * @param options
     *                     step spacing and traversal limits
     * @param callback
     *                     non-air cell/sample callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double dirX, double dirY, double dirZ,
                               double initialPower, FixedStepOptions options, FixedStepCallback callback) {
        return cast(world, startX, startY, startZ, dirX, dirY, dirZ, initialPower,
                options, false, null, 0, callback);
    }

    /**
     * Marches a fixed-step ray with explicit options and optional cross-ray chunk caching.
     *
     * @param world
     *                     world to traverse
     * @param startX
     *                     ray origin X coordinate
     * @param startY
     *                     ray origin Y coordinate
     * @param startZ
     *                     ray origin Z coordinate
     * @param dirX
     *                     ray direction X component; need not be normalized
     * @param dirY
     *                     ray direction Y component; need not be normalized
     * @param dirZ
     *                     ray direction Z component; need not be normalized
     * @param initialPower
     *                     positive finite starting power/energy
     * @param options
     *                     step spacing and traversal limits
     * @param useCache
     *                     whether to share the supplied workspace chunk cache across casts
     * @param workspace
     *                     optional per-caller workspace, used when {@code useCache} is {@code true}
     * @param callback
     *                     non-air cell/sample callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double dirX, double dirY, double dirZ,
                               double initialPower, FixedStepOptions options,
                               boolean useCache, @Nullable RaycastWorkspace workspace,
                               FixedStepCallback callback) {
        return cast(world, startX, startY, startZ, dirX, dirY, dirZ, initialPower,
                options, useCache, workspace, 0, callback);
    }

    /**
     * Marches a fixed-step ray with explicit options, optional caching, and ray metadata.
     *
     * @param world
     *                     world to traverse
     * @param startX
     *                     ray origin X coordinate
     * @param startY
     *                     ray origin Y coordinate
     * @param startZ
     *                     ray origin Z coordinate
     * @param dirX
     *                     ray direction X component; need not be normalized
     * @param dirY
     *                     ray direction Y component; need not be normalized
     * @param dirZ
     *                     ray direction Z component; need not be normalized
     * @param initialPower
     *                     positive finite starting power/energy
     * @param options
     *                     step spacing and traversal limits
     * @param useCache
     *                     whether to share the supplied workspace chunk cache across casts
     * @param workspace
     *                     optional per-caller workspace, used when {@code useCache} is {@code true}
     * @param rayIndex
     *                     caller-supplied ray index passed to the callback
     * @param callback
     *                     non-air cell/sample callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double dirX, double dirY, double dirZ,
                               double initialPower, FixedStepOptions options,
                               boolean useCache, @Nullable RaycastWorkspace workspace,
                               int rayIndex, FixedStepCallback callback) {
        if (world == null || options == null || callback == null) {
            return false;
        }
        if (!Double.isFinite(startX) || !Double.isFinite(startY) || !Double.isFinite(startZ) ||
                !Double.isFinite(dirX) || !Double.isFinite(dirY) || !Double.isFinite(dirZ) ||
                !Double.isFinite(initialPower) || initialPower <= 0.0D) {
            return false;
        }

        double directionLengthSquared = dirX * dirX + dirY * dirY + dirZ * dirZ;
        if (!(directionLengthSquared > 0.0D) || !Double.isFinite(directionLengthSquared)) {
            return false;
        }
        double invDirectionLength = 1.0D / Math.sqrt(directionLengthSquared);
        double directionX = dirX * invDirectionLength;
        double directionY = dirY * invDirectionLength;
        double directionZ = dirZ * invDirectionLength;

        double stepLength = options.stepLength();
        double maxDistance = options.maxDistance();
        int maxSamples = Math.min(options.maxSamples(), FixedStepOptions.MAX_SAMPLES_LIMIT);
        boolean perSampleCallback = options.perSampleCallback();

        double stepX = directionX * stepLength;
        double stepY = directionY * stepLength;
        double stepZ = directionZ * stepLength;

        double x = startX;
        double y = startY;
        double z = startZ;
        double power = initialPower;

        Chunk cachedChunk = null;
        int cachedChunkX = Integer.MIN_VALUE;
        int cachedChunkZ = Integer.MIN_VALUE;

        int currentCellX = 0;
        int currentCellY = 0;
        int currentCellZ = 0;
        IBlockState currentState = AIR_STATE;
        boolean currentNonAir = false;
        int currentSampleCount = 0;
        int currentFirstSample = 0;
        boolean delivered = false;

        int sampleIndex = 0;
        while (sampleIndex < maxSamples) {
            double sampleDistance = sampleIndex * stepLength;
            if (sampleDistance > maxDistance) {
                break;
            }

            int cellX = MathHelper.floor(x);
            int cellY = MathHelper.floor(y);
            int cellZ = MathHelper.floor(z);
            boolean newCell = sampleIndex == 0 || cellX != currentCellX || cellY != currentCellY ||
                    cellZ != currentCellZ;
            if (newCell) {
                if (sampleIndex > 0 && !perSampleCallback && currentNonAir && currentSampleCount > 0) {
                    delivered = true;
                    power = callback.onCell(world, currentCellX, currentCellY, currentCellZ, currentState,
                            currentSampleCount, power, stepLength, currentFirstSample, rayIndex);
                    if (!(power > 0.0D)) {
                        return true;
                    }
                }
                currentCellX = cellX;
                currentCellY = cellY;
                currentCellZ = cellZ;
                currentSampleCount = 0;
                currentFirstSample = sampleIndex;
                if (cellY < 0 || cellY >= 256) {
                    currentState = AIR_STATE;
                } else {
                    int chunkX = cellX >> 4;
                    int chunkZ = cellZ >> 4;
                    if (cachedChunk == null || chunkX != cachedChunkX || chunkZ != cachedChunkZ) {
                        cachedChunk = useCache && workspace != null ?
                                workspace.getChunk(world, chunkX, chunkZ) :
                                world.getChunk(chunkX, chunkZ);
                        cachedChunkX = chunkX;
                        cachedChunkZ = chunkZ;
                    }
                    currentState = cachedChunk.getBlockState(cellX, cellY, cellZ);
                }
                currentNonAir = currentState.getMaterial() != Material.AIR;
            }

            if (currentNonAir) {
                if (perSampleCallback) {
                    delivered = true;
                    power = callback.onCell(world, currentCellX, currentCellY, currentCellZ, currentState,
                            1, power, stepLength, sampleIndex, rayIndex);
                    if (!(power > 0.0D)) {
                        return true;
                    }
                } else {
                    if (currentSampleCount == 0) {
                        currentFirstSample = sampleIndex;
                    }
                    currentSampleCount++;
                }
            }

            sampleIndex++;
            x += stepX;
            y += stepY;
            z += stepZ;
        }

        if (!perSampleCallback && currentNonAir && currentSampleCount > 0) {
            delivered = true;
            callback.onCell(world, currentCellX, currentCellY, currentCellZ, currentState,
                    currentSampleCount, power, stepLength, currentFirstSample, rayIndex);
        }
        return delivered;
    }

    /**
     * Marches every ray from a distribution with explicit options and no shared cache.
     *
     * @param world
     *                     world to traverse
     * @param startX
     *                     shared ray origin X coordinate
     * @param startY
     *                     shared ray origin Y coordinate
     * @param startZ
     *                     shared ray origin Z coordinate
     * @param distribution
     *                     deterministic ray distribution
     * @param seed
     *                     seed passed to the distribution
     * @param initialPower
     *                     positive finite base power; multiplied by each ray's weight
     * @param options
     *                     step spacing and traversal limits
     * @param callback
     *                     non-air cell/sample callback
     * @return number of rays that invoked the callback at least once
     */
    public static int castRays(World world, double startX, double startY, double startZ,
                               RayDistribution distribution, long seed, double initialPower,
                               FixedStepOptions options, FixedStepCallback callback) {
        return castRays(world, startX, startY, startZ, distribution, seed, initialPower,
                options, false, null, callback);
    }

    /**
     * Marches every ray from a distribution with explicit options and optional cross-ray caching.
     * <p>
     * The distribution is sampled in index order and each ray receives its index as callback
     * metadata. A single reusable {@link RaySample} is allocated per call, not per ray.
     *
     * @param world
     *                     world to traverse
     * @param startX
     *                     shared ray origin X coordinate
     * @param startY
     *                     shared ray origin Y coordinate
     * @param startZ
     *                     shared ray origin Z coordinate
     * @param distribution
     *                     deterministic ray distribution
     * @param seed
     *                     seed passed to the distribution
     * @param initialPower
     *                     positive finite base power; multiplied by each ray's weight
     * @param options
     *                     step spacing and traversal limits
     * @param useCache
     *                     whether to share the supplied workspace chunk cache across rays
     * @param workspace
     *                     optional per-caller workspace, used when {@code useCache} is {@code true}
     * @param callback
     *                     non-air cell/sample callback
     * @return number of rays that invoked the callback at least once
     */
    public static int castRays(World world, double startX, double startY, double startZ,
                               RayDistribution distribution, long seed, double initialPower,
                               FixedStepOptions options, boolean useCache,
                               @Nullable RaycastWorkspace workspace, FixedStepCallback callback) {
        if (world == null || distribution == null || options == null || callback == null) {
            return 0;
        }
        if (!Double.isFinite(startX) || !Double.isFinite(startY) || !Double.isFinite(startZ) ||
                !Double.isFinite(initialPower) || initialPower <= 0.0D) {
            return 0;
        }
        int rayCount = distribution.rayCount();
        if (rayCount <= 0) {
            return 0;
        }
        RaySample sample = new RaySample();
        int deliveredRays = 0;
        for (int rayIndex = 0; rayIndex < rayCount; rayIndex++) {
            distribution.getRay(rayIndex, seed, sample);
            if (cast(world, startX, startY, startZ, sample.x(), sample.y(), sample.z(),
                    initialPower * sample.weight(), options, useCache, workspace, rayIndex, callback)) {
                deliveredRays++;
            }
        }
        return deliveredRays;
    }
}
