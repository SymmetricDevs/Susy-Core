package supersymmetry.api.raycast;

import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import org.jspecify.annotations.Nullable;

/**
 * Adaptive sampled raycaster for ideal ballistic trajectories under constant downward gravity.
 * <p>
 * The trajectory is the exact constant-acceleration path
 * {@code p(t) = p0 + v0 * t - 0.5 * g * t^2 * (0, 1, 0)}, with positive Y pointing upwards.
 * Gravity may be zero for a straight trajectory. Coordinates use Minecraft's block/ metre
 * convention, and time, velocity, and gravity must use consistent units.
 * <p>
 * The marcher evaluates the trajectory analytically and chooses each time step dynamically rather
 * than using a fixed time increment. The step is bounded by:
 * <ul>
 * <li>a maximum spatial chord length, so fast projectiles do not overshoot multiple blocks at once,
 * </li>
 * <li>a maximum chord-to-arc deviation implied by the known constant acceleration, so slow or
 * sharply curving portions of the trajectory are sampled more densely, and</li>
 * <li>the remaining time and distance limits.</li>
 * </ul>
 * Non-air cells are delivered once per entry, while air cells are skipped. When a non-air cell is
 * discovered between samples, a short binary search refines the exact entry time, position, and
 * velocity within that step before invoking the callback. This keeps hit points accurate without
 * requiring a full voxel-boundary DDA traversal.
 * <p>
 * All state is local to a cast, so the class is reentrant and has no shared mutable state. Each cast
 * always caches its current chunk locally for the duration of that cast. Cross-ray caching is
 * opt-in per call via {@link RaycastWorkspace}.
 */
public final class BallisticRaycaster {

    /** Air state used for out-of-height cells and fast-path air checks. */
    private static final IBlockState AIR_STATE = Blocks.AIR.getDefaultState();

    /** Number of binary search iterations used to refine non-air cell entry. */
    private static final int ENTRY_REFINEMENT_ITERATIONS = 20;

    /** Number of binary search iterations used to clamp a step to the distance limit. */
    private static final int DISTANCE_CLAMP_ITERATIONS = 24;

    private BallisticRaycaster() {}

    /**
     * Casts a ballistic trajectory with default options and ray index zero.
     *
     * @param world
     *                  world to traverse
     * @param startX
     *                  launch X coordinate
     * @param startY
     *                  launch Y coordinate
     * @param startZ
     *                  launch Z coordinate
     * @param velocityX
     *                  initial X velocity
     * @param velocityY
     *                  initial Y velocity
     * @param velocityZ
     *                  initial Z velocity
     * @param gravity
     *                  downward gravitational acceleration magnitude; must be finite and
     *                  non-negative
     * @param callback
     *                  non-air cell entry callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double velocityX, double velocityY, double velocityZ,
                               double gravity, BallisticCallback callback) {
        return cast(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                BallisticOptions.DEFAULT, false, null, 0, callback);
    }

    /**
     * Casts a ballistic trajectory with explicit options and ray index zero.
     *
     * @param world
     *                  world to traverse
     * @param startX
     *                  launch X coordinate
     * @param startY
     *                  launch Y coordinate
     * @param startZ
     *                  launch Z coordinate
     * @param velocityX
     *                  initial X velocity
     * @param velocityY
     *                  initial Y velocity
     * @param velocityZ
     *                  initial Z velocity
     * @param gravity
     *                  downward gravitational acceleration magnitude; must be finite and
     *                  non-negative
     * @param options
     *                  time, distance, sample, and dynamic stepping limits
     * @param callback
     *                  non-air cell entry callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double velocityX, double velocityY, double velocityZ,
                               double gravity, BallisticOptions options, BallisticCallback callback) {
        return cast(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                options, false, null, 0, callback);
    }

    /**
     * Casts a ballistic trajectory with explicit options and optional cross-ray chunk caching.
     *
     * @param world
     *                  world to traverse
     * @param startX
     *                  launch X coordinate
     * @param startY
     *                  launch Y coordinate
     * @param startZ
     *                  launch Z coordinate
     * @param velocityX
     *                  initial X velocity
     * @param velocityY
     *                  initial Y velocity
     * @param velocityZ
     *                  initial Z velocity
     * @param gravity
     *                  downward gravitational acceleration magnitude; must be finite and
     *                  non-negative
     * @param options
     *                  time, distance, sample, and dynamic stepping limits
     * @param useCache
     *                  whether to share the supplied workspace chunk cache across casts
     * @param workspace
     *                  optional per-caller workspace, used when {@code useCache} is
     *                  {@code true}
     * @param callback
     *                  non-air cell entry callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double velocityX, double velocityY, double velocityZ,
                               double gravity, BallisticOptions options,
                               boolean useCache, @Nullable RaycastWorkspace workspace,
                               BallisticCallback callback) {
        return cast(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                options, useCache, workspace, 0, callback);
    }

    /**
     * Casts a ballistic trajectory using vectors with explicit options and default caching.
     *
     * @param world
     *                 world to traverse
     * @param start
     *                 launch position
     * @param velocity
     *                 initial velocity
     * @param gravity
     *                 downward gravitational acceleration magnitude; must be finite and
     *                 non-negative
     * @param options
     *                 time, distance, sample, and dynamic stepping limits
     * @param callback
     *                 non-air cell entry callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, Vec3d start, Vec3d velocity, double gravity,
                               BallisticOptions options, BallisticCallback callback) {
        if (start == null || velocity == null) {
            return false;
        }
        return cast(world, start.x, start.y, start.z, velocity.x, velocity.y, velocity.z, gravity,
                options, false, null, 0, callback);
    }

    /**
     * Casts a ballistic trajectory using vectors with default options and ray index zero.
     *
     * @param world
     *                 world to traverse
     * @param start
     *                 launch position
     * @param velocity
     *                 initial velocity
     * @param gravity
     *                 downward gravitational acceleration magnitude; must be finite and
     *                 non-negative
     * @param callback
     *                 non-air cell entry callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, Vec3d start, Vec3d velocity, double gravity,
                               BallisticCallback callback) {
        if (start == null || velocity == null) {
            return false;
        }
        return cast(world, start.x, start.y, start.z, velocity.x, velocity.y, velocity.z, gravity,
                BallisticOptions.DEFAULT, false, null, 0, callback);
    }

    /**
     * Casts a ballistic trajectory with explicit options, optional caching, and ray metadata.
     *
     * @param world
     *                  world to traverse
     * @param startX
     *                  launch X coordinate
     * @param startY
     *                  launch Y coordinate
     * @param startZ
     *                  launch Z coordinate
     * @param velocityX
     *                  initial X velocity
     * @param velocityY
     *                  initial Y velocity
     * @param velocityZ
     *                  initial Z velocity
     * @param gravity
     *                  downward gravitational acceleration magnitude; must be finite and
     *                  non-negative
     * @param options
     *                  time, distance, sample, and dynamic stepping limits
     * @param useCache
     *                  whether to share the supplied workspace chunk cache across casts
     * @param workspace
     *                  optional per-caller workspace, used when {@code useCache} is
     *                  {@code true}
     * @param rayIndex
     *                  caller-supplied ray index passed to the callback
     * @param callback
     *                  non-air cell entry callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double velocityX, double velocityY, double velocityZ,
                               double gravity, BallisticOptions options,
                               boolean useCache, @Nullable RaycastWorkspace workspace,
                               int rayIndex, BallisticCallback callback) {
        return castInternal(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                options, useCache, workspace, null, rayIndex, callback);
    }

    /**
     * Casts a ballistic trajectory with explicit options and records adaptive sample points into a
     * caller-owned path buffer.
     *
     * @param world
     *                  world to traverse
     * @param startX
     *                  launch X coordinate
     * @param startY
     *                  launch Y coordinate
     * @param startZ
     *                  launch Z coordinate
     * @param velocityX
     *                  initial X velocity
     * @param velocityY
     *                  initial Y velocity
     * @param velocityZ
     *                  initial Z velocity
     * @param gravity
     *                  downward gravitational acceleration magnitude; must be finite and
     *                  non-negative
     * @param options
     *                  time, distance, sample, and dynamic stepping limits
     * @param path
     *                  path buffer to clear and fill with adaptive samples, or {@code null}
     * @param callback
     *                  non-air cell entry callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double velocityX, double velocityY, double velocityZ,
                               double gravity, BallisticOptions options,
                               @Nullable BallisticPath path, BallisticCallback callback) {
        return castInternal(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                options, false, null, path, 0, callback);
    }

    /**
     * Casts a ballistic trajectory with explicit options, optional caching, ray metadata, and a
     * caller-owned path buffer.
     *
     * @param world
     *                  world to traverse
     * @param startX
     *                  launch X coordinate
     * @param startY
     *                  launch Y coordinate
     * @param startZ
     *                  launch Z coordinate
     * @param velocityX
     *                  initial X velocity
     * @param velocityY
     *                  initial Y velocity
     * @param velocityZ
     *                  initial Z velocity
     * @param gravity
     *                  downward gravitational acceleration magnitude; must be finite and
     *                  non-negative
     * @param options
     *                  time, distance, sample, and dynamic stepping limits
     * @param useCache
     *                  whether to share the supplied workspace chunk cache across casts
     * @param workspace
     *                  optional per-caller workspace, used when {@code useCache} is
     *                  {@code true}
     * @param path
     *                  path buffer to clear and fill with adaptive samples, or {@code null}
     * @param rayIndex
     *                  caller-supplied ray index passed to the callback
     * @param callback
     *                  non-air cell entry callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, double startX, double startY, double startZ,
                               double velocityX, double velocityY, double velocityZ,
                               double gravity, BallisticOptions options,
                               boolean useCache, @Nullable RaycastWorkspace workspace,
                               @Nullable BallisticPath path, int rayIndex,
                               BallisticCallback callback) {
        return castInternal(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                options, useCache, workspace, path, rayIndex, callback);
    }

    /**
     * Casts a ballistic trajectory using vectors with explicit options and an optional path buffer.
     *
     * @param world
     *                 world to traverse
     * @param start
     *                 launch position
     * @param velocity
     *                 initial velocity
     * @param gravity
     *                 downward gravitational acceleration magnitude; must be finite and
     *                 non-negative
     * @param options
     *                 time, distance, sample, and dynamic stepping limits
     * @param path
     *                 path buffer to clear and fill with adaptive samples, or {@code null}
     * @param callback
     *                 non-air cell entry callback
     * @return {@code true} if the callback was invoked at least once
     */
    public static boolean cast(World world, Vec3d start, Vec3d velocity, double gravity,
                               BallisticOptions options, @Nullable BallisticPath path,
                               BallisticCallback callback) {
        if (start == null || velocity == null) {
            return false;
        }
        return castInternal(world, start.x, start.y, start.z, velocity.x, velocity.y, velocity.z,
                gravity, options, false, null, path, 0, callback);
    }

    /**
     * Shared ballistic cast implementation with optional path recording.
     */
    static boolean castInternal(World world, double startX, double startY, double startZ,
                                double velocityX, double velocityY, double velocityZ,
                                double gravity, @Nullable BallisticOptions options,
                                boolean useCache, @Nullable RaycastWorkspace workspace,
                                @Nullable BallisticPath path, int rayIndex,
                                @Nullable BallisticCallback callback) {
        if (world == null || options == null || callback == null) {
            if (path != null) {
                path.clear();
            }
            return false;
        }
        if (!Double.isFinite(startX) || !Double.isFinite(startY) || !Double.isFinite(startZ) ||
                !Double.isFinite(velocityX) || !Double.isFinite(velocityY) ||
                !Double.isFinite(velocityZ) || !Double.isFinite(gravity) || gravity < 0.0D) {
            if (path != null) {
                path.clear();
            }
            return false;
        }
        if (path != null) {
            path.clear();
            path.addSample(0.0D, startX, startY, startZ, velocityX, velocityY, velocityZ, 0.0D);
        }

        double halfGravity = 0.5D * gravity;
        double maxTime = options.maxTime();
        double maxDistance = options.maxDistance();
        boolean distanceLimited = !Double.isInfinite(maxDistance);
        int maxSamples = options.maxSamples();
        double maxStepLength = options.maxStepLength();
        double curvatureStep = gravity > 0.0D ?
                Math.sqrt(8.0D * options.maxChordError() / gravity) :
                Double.POSITIVE_INFINITY;
        double stepAccelerationTerm = 2.0D * gravity * maxStepLength;

        double time = 0.0D;
        double x = startX;
        double y = startY;
        double z = startZ;
        double velocityYAtTime = velocityY;
        double speed = Math.sqrt(velocityX * velocityX + velocityYAtTime * velocityYAtTime +
                velocityZ * velocityZ);
        double distance = 0.0D;
        double previousTime = 0.0D;
        double previousDistance = 0.0D;
        double previousSpeed = speed;

        Chunk cachedChunk = null;
        int cachedChunkX = Integer.MIN_VALUE;
        int cachedChunkZ = Integer.MIN_VALUE;

        int currentCellX = 0;
        int currentCellY = 0;
        int currentCellZ = 0;
        IBlockState currentState = AIR_STATE;
        boolean currentNonAir = false;
        boolean hasCurrentCell = false;
        boolean delivered = false;
        boolean distanceReached = false;

        int sampleIndex = 0;
        while (sampleIndex < maxSamples) {
            int cellX = MathHelper.floor(x);
            int cellY = MathHelper.floor(y);
            int cellZ = MathHelper.floor(z);
            if (!hasCurrentCell || cellX != currentCellX || cellY != currentCellY || cellZ != currentCellZ) {
                currentCellX = cellX;
                currentCellY = cellY;
                currentCellZ = cellZ;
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
                hasCurrentCell = true;

                if (currentNonAir) {
                    double entryTime = time;
                    double entryX = x;
                    double entryY = y;
                    double entryZ = z;
                    double entryVelocityY = velocityYAtTime;
                    double entryDistance = distance;
                    if (sampleIndex > 0) {
                        double low = previousTime;
                        double high = time;
                        for (int iteration = 0; iteration < ENTRY_REFINEMENT_ITERATIONS; iteration++) {
                            double mid = (low + high) * 0.5D;
                            double midX = startX + velocityX * mid;
                            double midY = startY + velocityY * mid - halfGravity * mid * mid;
                            double midZ = startZ + velocityZ * mid;
                            if (MathHelper.floor(midX) == cellX &&
                                    MathHelper.floor(midY) == cellY &&
                                    MathHelper.floor(midZ) == cellZ) {
                                high = mid;
                            } else {
                                low = mid;
                            }
                        }
                        entryTime = high;
                        entryX = startX + velocityX * entryTime;
                        entryY = startY + velocityY * entryTime - halfGravity * entryTime * entryTime;
                        entryZ = startZ + velocityZ * entryTime;
                        entryVelocityY = velocityY - gravity * entryTime;
                        double entrySpeed = Math.sqrt(velocityX * velocityX +
                                entryVelocityY * entryVelocityY + velocityZ * velocityZ);
                        entryDistance = previousDistance +
                                0.5D * (previousSpeed + entrySpeed) * (entryTime - previousTime);
                    }
                    delivered = true;
                    if (!callback.onCell(world, cellX, cellY, cellZ, currentState,
                            entryTime, entryX, entryY, entryZ,
                            velocityX, entryVelocityY, velocityZ, entryDistance, rayIndex)) {
                        if (path != null) {
                            path.truncateAfter(entryTime);
                            if (path.isEmpty() || path.timeAt(path.size() - 1) < entryTime) {
                                path.addSample(entryTime, entryX, entryY, entryZ,
                                        velocityX, entryVelocityY, velocityZ, entryDistance);
                            }
                        }
                        return true;
                    }
                }
            }

            if (distanceReached) {
                break;
            }
            sampleIndex++;
            if (sampleIndex >= maxSamples) {
                break;
            }

            double remainingTime = maxTime - time;
            if (!(remainingTime > 0.0D)) {
                break;
            }
            if (distanceLimited && !(maxDistance - distance > 0.0D)) {
                break;
            }

            double denominator = speed + Math.sqrt(speed * speed + stepAccelerationTerm);
            if (!(denominator > 0.0D)) {
                break;
            }
            double stepTime = (2.0D * maxStepLength) / denominator;
            if (curvatureStep < stepTime) {
                stepTime = curvatureStep;
            }
            if (remainingTime < stepTime) {
                stepTime = remainingTime;
            }
            if (!(stepTime > 0.0D)) {
                break;
            }

            double nextTime = time + stepTime;
            if (nextTime > maxTime) {
                nextTime = maxTime;
                stepTime = nextTime - time;
                if (!(stepTime > 0.0D)) {
                    break;
                }
            }

            double nextX = startX + velocityX * nextTime;
            double nextY = startY + velocityY * nextTime - halfGravity * nextTime * nextTime;
            double nextZ = startZ + velocityZ * nextTime;
            double nextVelocityY = velocityY - gravity * nextTime;
            double nextSpeed = Math.sqrt(velocityX * velocityX + nextVelocityY * nextVelocityY +
                    velocityZ * velocityZ);
            double segmentDistance = 0.5D * (speed + nextSpeed) * stepTime;
            boolean reachedDistanceNow = false;

            if (distanceLimited) {
                double remainingDistance = maxDistance - distance;
                if (segmentDistance >= remainingDistance) {
                    double low = 0.0D;
                    double high = stepTime;
                    for (int iteration = 0; iteration < DISTANCE_CLAMP_ITERATIONS; iteration++) {
                        double mid = (low + high) * 0.5D;
                        double midVelocityY = velocityY - gravity * (time + mid);
                        double midSpeed = Math.sqrt(velocityX * velocityX +
                                midVelocityY * midVelocityY + velocityZ * velocityZ);
                        double midDistance = 0.5D * (speed + midSpeed) * mid;
                        if (midDistance <= remainingDistance) {
                            low = mid;
                        } else {
                            high = mid;
                        }
                    }
                    stepTime = low;
                    if (!(stepTime > 0.0D)) {
                        break;
                    }
                    nextTime = time + stepTime;
                    nextX = startX + velocityX * nextTime;
                    nextY = startY + velocityY * nextTime - halfGravity * nextTime * nextTime;
                    nextZ = startZ + velocityZ * nextTime;
                    nextVelocityY = velocityY - gravity * nextTime;
                    nextSpeed = Math.sqrt(velocityX * velocityX + nextVelocityY * nextVelocityY +
                            velocityZ * velocityZ);
                    segmentDistance = remainingDistance;
                    reachedDistanceNow = true;
                }
            }

            previousTime = time;
            previousDistance = distance;
            previousSpeed = speed;
            time = nextTime;
            x = nextX;
            y = nextY;
            z = nextZ;
            velocityYAtTime = nextVelocityY;
            speed = nextSpeed;
            distance += segmentDistance;
            distanceReached = reachedDistanceNow;
            if (path != null) {
                path.addSample(time, x, y, z, velocityX, velocityYAtTime, velocityZ, distance);
            }
        }
        return delivered;
    }

    /**
     * Computes the final trajectory time reached by a cast under the supplied limits and sample
     * budget, without touching the world.
     *
     * @param velocityX
     *                  initial X velocity
     * @param velocityY
     *                  initial Y velocity
     * @param velocityZ
     *                  initial Z velocity
     * @param gravity
     *                  downward gravitational acceleration magnitude
     * @param options
     *                  trajectory limits
     * @return elapsed time at which the cast stops
     */
    static double computeEndTime(double velocityX, double velocityY, double velocityZ,
                                 double gravity, @Nullable BallisticOptions options) {
        if (options == null || !Double.isFinite(velocityX) || !Double.isFinite(velocityY) ||
                !Double.isFinite(velocityZ) || !Double.isFinite(gravity) || gravity < 0.0D) {
            return 0.0D;
        }

        double maxTime = options.maxTime();
        double maxDistance = options.maxDistance();
        boolean distanceLimited = !Double.isInfinite(maxDistance);
        int maxSamples = options.maxSamples();
        double maxStepLength = options.maxStepLength();
        double curvatureStep = gravity > 0.0D ?
                Math.sqrt(8.0D * options.maxChordError() / gravity) :
                Double.POSITIVE_INFINITY;
        double stepAccelerationTerm = 2.0D * gravity * maxStepLength;

        double time = 0.0D;
        double distance = 0.0D;
        double speed = Math.sqrt(velocityX * velocityX + velocityY * velocityY +
                velocityZ * velocityZ);
        boolean distanceReached = false;
        int sampleIndex = 0;
        while (sampleIndex < maxSamples) {
            if (distanceReached) {
                break;
            }
            sampleIndex++;
            if (sampleIndex >= maxSamples) {
                break;
            }

            double remainingTime = maxTime - time;
            if (!(remainingTime > 0.0D)) {
                break;
            }
            if (distanceLimited && !(maxDistance - distance > 0.0D)) {
                break;
            }

            double denominator = speed + Math.sqrt(speed * speed + stepAccelerationTerm);
            if (!(denominator > 0.0D)) {
                break;
            }
            double stepTime = (2.0D * maxStepLength) / denominator;
            if (curvatureStep < stepTime) {
                stepTime = curvatureStep;
            }
            if (remainingTime < stepTime) {
                stepTime = remainingTime;
            }
            if (!(stepTime > 0.0D)) {
                break;
            }

            double nextTime = time + stepTime;
            if (nextTime > maxTime) {
                nextTime = maxTime;
                stepTime = nextTime - time;
                if (!(stepTime > 0.0D)) {
                    break;
                }
            }

            double nextVelocityY = velocityY - gravity * nextTime;
            double nextSpeed = Math.sqrt(velocityX * velocityX + nextVelocityY * nextVelocityY +
                    velocityZ * velocityZ);
            double segmentDistance = 0.5D * (speed + nextSpeed) * stepTime;
            boolean reachedDistanceNow = false;
            if (distanceLimited) {
                double remainingDistance = maxDistance - distance;
                if (segmentDistance >= remainingDistance) {
                    double low = 0.0D;
                    double high = stepTime;
                    for (int iteration = 0; iteration < DISTANCE_CLAMP_ITERATIONS; iteration++) {
                        double mid = (low + high) * 0.5D;
                        double midVelocityY = velocityY - gravity * (time + mid);
                        double midSpeed = Math.sqrt(velocityX * velocityX +
                                midVelocityY * midVelocityY + velocityZ * velocityZ);
                        double midDistance = 0.5D * (speed + midSpeed) * mid;
                        if (midDistance <= remainingDistance) {
                            low = mid;
                        } else {
                            high = mid;
                        }
                    }
                    stepTime = low;
                    if (!(stepTime > 0.0D)) {
                        break;
                    }
                    nextTime = time + stepTime;
                    nextVelocityY = velocityY - gravity * nextTime;
                    nextSpeed = Math.sqrt(velocityX * velocityX + nextVelocityY * nextVelocityY +
                            velocityZ * velocityZ);
                    segmentDistance = remainingDistance;
                    reachedDistanceNow = true;
                }
            }

            time = nextTime;
            speed = nextSpeed;
            distance += segmentDistance;
            distanceReached = reachedDistanceNow;
        }
        return time;
    }

    /**
     * Computes the exact arc length of a constant-gravity trajectory up to the given time.
     *
     * @param velocityX
     *                  initial X velocity
     * @param velocityY
     *                  initial Y velocity
     * @param velocityZ
     *                  initial Z velocity
     * @param gravity
     *                  downward gravitational acceleration magnitude
     * @param time
     *                  elapsed time
     * @return arc length from launch, in blocks
     */
    static double arcLength(double velocityX, double velocityY, double velocityZ,
                            double gravity, double time) {
        if (!(time > 0.0D)) {
            return 0.0D;
        }
        if (gravity == 0.0D) {
            return Math.sqrt(velocityX * velocityX + velocityY * velocityY +
                    velocityZ * velocityZ) * time;
        }
        double horizontalSquared = velocityX * velocityX + velocityZ * velocityZ;
        double horizontalSpeed = Math.sqrt(horizontalSquared);
        double startVertical = velocityY;
        double endVertical = velocityY - gravity * time;
        double startTerm = speedAntiderivative(horizontalSquared, horizontalSpeed, startVertical);
        double endTerm = speedAntiderivative(horizontalSquared, horizontalSpeed, endVertical);
        double length = (startTerm - endTerm) / gravity;
        return length > 0.0D ? length : 0.0D;
    }

    /**
     * Evaluates the antiderivative of {@code sqrt(horizontalSquared + verticalSquared)} with respect
     * to vertical velocity.
     *
     * @param horizontalSquared
     *                          squared horizontal speed
     * @param horizontalSpeed
     *                          horizontal speed
     * @param vertical
     *                          vertical velocity component
     * @return antiderivative value
     */
    private static double speedAntiderivative(double horizontalSquared, double horizontalSpeed,
                                              double vertical) {
        double radial = Math.sqrt(horizontalSquared + vertical * vertical);
        double term = 0.5D * vertical * radial;
        if (horizontalSpeed > 1.0E-12D) {
            term += 0.5D * horizontalSquared * asinh(vertical / horizontalSpeed);
        }
        return term;
    }

    /**
     * Java 8-compatible inverse hyperbolic sine.
     *
     * @param value
     *              input value
     * @return {@code asinh(value)}
     */
    private static double asinh(double value) {
        double absolute = Math.abs(value);
        if (absolute < 1.0E-4D) {
            return value - value * value * value / 6.0D;
        }
        double result = Math.log(absolute + Math.sqrt(absolute * absolute + 1.0D));
        return value < 0.0D ? -result : result;
    }
}
