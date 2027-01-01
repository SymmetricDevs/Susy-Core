package supersymmetry.api.raycast;

import java.util.List;
import java.util.function.Predicate;

import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import org.jspecify.annotations.Nullable;

/**
 * Entity hit testing along ideal ballistic trajectories under constant downward gravity.
 * <p>
 * This is the ballistic companion to {@link EntityRaycaster}. Instead of intersecting a straight
 * segment with entity bounding boxes, it finds the earliest time at which the parabola
 * {@code p(t) = p0 + v0 * t - 0.5 * g * t^2 * (0, 1, 0)} enters an entity's current bounding box.
 * The intersection is solved analytically per candidate entity, so it does not depend on the
 * adaptive sample spacing used for block traversal.
 * <p>
 * Only the nearest intersected entity is reported. Ties are resolved in iteration order, so the
 * first entity encountered wins when two boxes are entered at the same time. Sub-part hitboxes,
 * entity-part damage multipliers, and game rules are left to the caller.
 * <p>
 * The {@link Iterable} overloads perform no raycaster allocation beyond local primitives. The
 * {@link World} overloads build a trajectory bounding box, query the world's entity list, and then
 * select the nearest hit.
 */
public final class BallisticEntityRaycaster {

    /** Small expansion used to avoid missing boxes that touch the trajectory bounding box. */
    private static final double EPSILON = 1.0E-7D;

    /** Tolerance used when checking a near-tangent quadratic discriminant. */
    private static final double DISCRIMINANT_EPSILON = 1.0E-9D;

    private BallisticEntityRaycaster() {}

    /**
     * Casts a ballistic trajectory against entities in the world with default options and ray index
     * zero.
     *
     * @param world
     *                  world to query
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
     * @param excluded
     *                  entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                  additional candidate filter, or {@code null}
     * @param consumer
     *                  entity hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(World world, double startX, double startY, double startZ,
                                     double velocityX, double velocityY, double velocityZ,
                                     double gravity, @Nullable Entity excluded,
                                     @Nullable Predicate<? super Entity> filter,
                                     BallisticEntityHitConsumer consumer) {
        return castEntity(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                BallisticOptions.DEFAULT, excluded, filter, 0, consumer);
    }

    /**
     * Casts a ballistic trajectory against entities in the world with explicit options.
     *
     * @param world
     *                  world to query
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
     *                  trajectory limits
     * @param excluded
     *                  entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                  additional candidate filter, or {@code null}
     * @param consumer
     *                  entity hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(World world, double startX, double startY, double startZ,
                                     double velocityX, double velocityY, double velocityZ,
                                     double gravity, BallisticOptions options,
                                     @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                     BallisticEntityHitConsumer consumer) {
        return castEntity(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                options, excluded, filter, 0, consumer);
    }

    /**
     * Casts a ballistic trajectory against entities in the world with explicit options and ray
     * metadata.
     *
     * @param world
     *                  world to query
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
     *                  trajectory limits
     * @param excluded
     *                  entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                  additional candidate filter, or {@code null}
     * @param rayIndex
     *                  caller-supplied ray index passed to the callback
     * @param consumer
     *                  entity hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(World world, double startX, double startY, double startZ,
                                     double velocityX, double velocityY, double velocityZ,
                                     double gravity, BallisticOptions options,
                                     @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                     int rayIndex, BallisticEntityHitConsumer consumer) {
        return castEntityLimit(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                options, excluded, filter, Double.POSITIVE_INFINITY, rayIndex, consumer);
    }

    /**
     * Casts a ballistic trajectory against entities in the world using vectors with explicit
     * options.
     *
     * @param world
     *                 world to query
     * @param start
     *                 launch position
     * @param velocity
     *                 initial velocity
     * @param gravity
     *                 downward gravitational acceleration magnitude; must be finite and
     *                 non-negative
     * @param options
     *                 trajectory limits
     * @param excluded
     *                 entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                 additional candidate filter, or {@code null}
     * @param consumer
     *                 entity hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(World world, Vec3d start, Vec3d velocity, double gravity,
                                     BallisticOptions options, @Nullable Entity excluded,
                                     @Nullable Predicate<? super Entity> filter,
                                     BallisticEntityHitConsumer consumer) {
        if (start == null || velocity == null) {
            return false;
        }
        return castEntity(world, start.x, start.y, start.z, velocity.x, velocity.y, velocity.z, gravity,
                options, excluded, filter, 0, consumer);
    }

    /**
     * Casts a ballistic trajectory against a caller-provided collection of candidate entities with
     * default options and ray index zero.
     *
     * @param candidates
     *                   candidate entities to test
     * @param startX
     *                   launch X coordinate
     * @param startY
     *                   launch Y coordinate
     * @param startZ
     *                   launch Z coordinate
     * @param velocityX
     *                   initial X velocity
     * @param velocityY
     *                   initial Y velocity
     * @param velocityZ
     *                   initial Z velocity
     * @param gravity
     *                   downward gravitational acceleration magnitude; must be finite and
     *                   non-negative
     * @param consumer
     *                   entity hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(Iterable<? extends Entity> candidates,
                                     double startX, double startY, double startZ,
                                     double velocityX, double velocityY, double velocityZ,
                                     double gravity, BallisticEntityHitConsumer consumer) {
        return castEntity(candidates, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                BallisticOptions.DEFAULT, 0, consumer);
    }

    /**
     * Casts a ballistic trajectory against a caller-provided collection of candidate entities with
     * explicit options and ray metadata.
     *
     * @param candidates
     *                   candidate entities to test
     * @param startX
     *                   launch X coordinate
     * @param startY
     *                   launch Y coordinate
     * @param startZ
     *                   launch Z coordinate
     * @param velocityX
     *                   initial X velocity
     * @param velocityY
     *                   initial Y velocity
     * @param velocityZ
     *                   initial Z velocity
     * @param gravity
     *                   downward gravitational acceleration magnitude; must be finite and
     *                   non-negative
     * @param options
     *                   trajectory limits
     * @param rayIndex
     *                   caller-supplied ray index passed to the callback
     * @param consumer
     *                   entity hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(Iterable<? extends Entity> candidates,
                                     double startX, double startY, double startZ,
                                     double velocityX, double velocityY, double velocityZ,
                                     double gravity, BallisticOptions options, int rayIndex,
                                     BallisticEntityHitConsumer consumer) {
        return castEntityCandidates(candidates, startX, startY, startZ, velocityX, velocityY, velocityZ,
                gravity, options, Double.POSITIVE_INFINITY, rayIndex, consumer);
    }

    /**
     * Casts a ballistic trajectory against entities in the world, optionally limiting the time at
     * which an entity hit may occur.
     *
     * @param world
     *                     world to query
     * @param startX
     *                     launch X coordinate
     * @param startY
     *                     launch Y coordinate
     * @param startZ
     *                     launch Z coordinate
     * @param velocityX
     *                     initial X velocity
     * @param velocityY
     *                     initial Y velocity
     * @param velocityZ
     *                     initial Z velocity
     * @param gravity
     *                     downward gravitational acceleration magnitude
     * @param options
     *                     trajectory limits
     * @param excluded
     *                     entity to ignore, or {@code null}
     * @param filter
     *                     additional candidate filter, or {@code null}
     * @param maxTimeLimit
     *                     absolute hit-time limit, or positive infinity for no additional limit
     * @param rayIndex
     *                     caller-supplied ray index
     * @param consumer
     *                     entity hit callback
     * @return {@code true} if an entity was hit within the limit
     */
    static boolean castEntityLimit(World world, double startX, double startY, double startZ,
                                   double velocityX, double velocityY, double velocityZ,
                                   double gravity, BallisticOptions options,
                                   @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                   double maxTimeLimit, int rayIndex,
                                   BallisticEntityHitConsumer consumer) {
        if (!isValid(world != null, options, consumer, startX, startY, startZ,
                velocityX, velocityY, velocityZ, gravity)) {
            return false;
        }
        double endTime = Math.min(
                BallisticRaycaster.computeEndTime(velocityX, velocityY, velocityZ, gravity, options),
                maxTimeLimit);
        if (!(endTime >= 0.0D)) {
            return false;
        }

        double endX = startX + velocityX * endTime;
        double endY = startY + velocityY * endTime - 0.5D * gravity * endTime * endTime;
        double endZ = startZ + velocityZ * endTime;
        double minY = Math.min(startY, endY);
        double maxY = Math.max(startY, endY);
        if (gravity > 0.0D && velocityY > 0.0D) {
            double vertexTime = velocityY / gravity;
            if (vertexTime > 0.0D && vertexTime < endTime) {
                double vertexY = startY + velocityY * vertexTime - 0.5D * gravity * vertexTime * vertexTime;
                minY = Math.min(minY, vertexY);
                maxY = Math.max(maxY, vertexY);
            }
        }

        AxisAlignedBB searchBox = new AxisAlignedBB(
                Math.min(startX, endX) - EPSILON, minY - EPSILON,
                Math.min(startZ, endZ) - EPSILON, Math.max(startX, endX) + EPSILON,
                maxY + EPSILON, Math.max(startZ, endZ) + EPSILON);
        com.google.common.base.Predicate<Entity> guavaFilter = filter == null ? null : filter::test;
        List<Entity> candidates = world.getEntitiesInAABBexcluding(excluded, searchBox, guavaFilter);
        return castEntityCandidates(candidates, startX, startY, startZ, velocityX, velocityY, velocityZ,
                gravity, options, endTime, rayIndex, consumer);
    }

    /**
     * Casts a ballistic trajectory against a candidate iterable, optionally limiting the time at
     * which an entity hit may occur.
     *
     * @param candidates
     *                     candidate entities to test
     * @param startX
     *                     launch X coordinate
     * @param startY
     *                     launch Y coordinate
     * @param startZ
     *                     launch Z coordinate
     * @param velocityX
     *                     initial X velocity
     * @param velocityY
     *                     initial Y velocity
     * @param velocityZ
     *                     initial Z velocity
     * @param gravity
     *                     downward gravitational acceleration magnitude
     * @param options
     *                     trajectory limits
     * @param maxTimeLimit
     *                     absolute hit-time limit, or positive infinity for no additional limit
     * @param rayIndex
     *                     caller-supplied ray index
     * @param consumer
     *                     entity hit callback
     * @return {@code true} if an entity was hit within the limit
     */
    static boolean castEntityLimit(Iterable<? extends Entity> candidates,
                                   double startX, double startY, double startZ,
                                   double velocityX, double velocityY, double velocityZ,
                                   double gravity, BallisticOptions options,
                                   double maxTimeLimit, int rayIndex,
                                   BallisticEntityHitConsumer consumer) {
        if (!isValid(candidates != null, options, consumer, startX, startY, startZ,
                velocityX, velocityY, velocityZ, gravity)) {
            return false;
        }
        double endTime = Math.min(
                BallisticRaycaster.computeEndTime(velocityX, velocityY, velocityZ, gravity, options),
                maxTimeLimit);
        if (!(endTime >= 0.0D)) {
            return false;
        }
        return castEntityCandidates(candidates, startX, startY, startZ, velocityX, velocityY, velocityZ,
                gravity, options, endTime, rayIndex, consumer);
    }

    /**
     * Selects and reports the nearest entity hit from already-queried candidates.
     *
     * @param candidates
     *                   candidate entities
     * @param startX
     *                   launch X coordinate
     * @param startY
     *                   launch Y coordinate
     * @param startZ
     *                   launch Z coordinate
     * @param velocityX
     *                   initial X velocity
     * @param velocityY
     *                   initial Y velocity
     * @param velocityZ
     *                   initial Z velocity
     * @param gravity
     *                   downward gravitational acceleration magnitude
     * @param options
     *                   trajectory limits
     * @param timeLimit
     *                   absolute hit-time limit
     * @param rayIndex
     *                   caller-supplied ray index
     * @param consumer
     *                   entity hit callback
     * @return {@code true} if an entity was hit
     */
    private static boolean castEntityCandidates(Iterable<? extends Entity> candidates,
                                                double startX, double startY, double startZ,
                                                double velocityX, double velocityY, double velocityZ,
                                                double gravity, BallisticOptions options,
                                                double timeLimit, int rayIndex,
                                                BallisticEntityHitConsumer consumer) {
        if (candidates == null) {
            return false;
        }
        double bestTime = Double.POSITIVE_INFINITY;
        Entity bestEntity = null;

        for (Entity entity : candidates) {
            if (entity == null) {
                continue;
            }
            AxisAlignedBB box = entity.getEntityBoundingBox();
            if (box == null) {
                continue;
            }
            double entryTime = earliestIntersectionTime(box, startX, startY, startZ,
                    velocityX, velocityY, velocityZ, gravity, timeLimit);
            if (entryTime < bestTime) {
                bestTime = entryTime;
                bestEntity = entity;
            }
        }

        if (bestEntity == null) {
            return false;
        }

        AxisAlignedBB box = bestEntity.getEntityBoundingBox();
        double hitX = startX + velocityX * bestTime;
        double hitY = startY + velocityY * bestTime - 0.5D * gravity * bestTime * bestTime;
        double hitZ = startZ + velocityZ * bestTime;
        double velocityYAtHit = velocityY - gravity * bestTime;
        double distance = arcLength(velocityX, velocityY, velocityZ, gravity, bestTime);
        EnumFacing side = sideAtEntry(box, hitX, hitY, hitZ, bestTime);

        consumer.onHit(bestEntity, side, bestTime, hitX, hitY, hitZ,
                velocityX, velocityYAtHit, velocityZ, distance,
                relativePosition(hitX, box.minX, box.maxX),
                relativePosition(hitY, box.minY, box.maxY),
                relativePosition(hitZ, box.minZ, box.maxZ), rayIndex);
        return true;
    }

    /**
     * Validates shared cast arguments.
     *
     * @param validSource
     *                    whether the world or candidate collection is non-null
     * @param options
     *                    trajectory limits
     * @param consumer
     *                    hit consumer
     * @param startX
     *                    launch X coordinate
     * @param startY
     *                    launch Y coordinate
     * @param startZ
     *                    launch Z coordinate
     * @param velocityX
     *                    initial X velocity
     * @param velocityY
     *                    initial Y velocity
     * @param velocityZ
     *                    initial Z velocity
     * @param gravity
     *                    downward gravitational acceleration magnitude
     * @return whether all arguments are usable
     */
    private static boolean isValid(boolean validSource, @Nullable BallisticOptions options,
                                   @Nullable BallisticEntityHitConsumer consumer,
                                   double startX, double startY, double startZ,
                                   double velocityX, double velocityY, double velocityZ,
                                   double gravity) {
        return validSource && options != null && consumer != null &&
                Double.isFinite(startX) && Double.isFinite(startY) && Double.isFinite(startZ) &&
                Double.isFinite(velocityX) && Double.isFinite(velocityY) &&
                Double.isFinite(velocityZ) && Double.isFinite(gravity) && gravity >= 0.0D;
    }

    /**
     * Finds the earliest time in {@code [0, timeLimit]} when a ballistic trajectory enters an
     * axis-aligned bounding box. Returns positive infinity when there is no intersection.
     *
     * @param box
     *                  entity bounding box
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
     *                  downward gravitational acceleration magnitude
     * @param timeLimit
     *                  absolute hit-time limit
     * @return earliest intersection time, or positive infinity when missed
     */
    private static double earliestIntersectionTime(AxisAlignedBB box,
                                                   double startX, double startY, double startZ,
                                                   double velocityX, double velocityY, double velocityZ,
                                                   double gravity, double timeLimit) {
        double tMin = 0.0D;
        double tMax = timeLimit;

        if (velocityX == 0.0D) {
            if (startX < box.minX || startX > box.maxX) {
                return Double.POSITIVE_INFINITY;
            }
        } else {
            double t1 = (box.minX - startX) / velocityX;
            double t2 = (box.maxX - startX) / velocityX;
            if (t1 > t2) {
                double swap = t1;
                t1 = t2;
                t2 = swap;
            }
            if (t1 > tMin) {
                tMin = t1;
            }
            if (t2 < tMax) {
                tMax = t2;
            }
            if (tMin > tMax) {
                return Double.POSITIVE_INFINITY;
            }
        }

        if (velocityZ == 0.0D) {
            if (startZ < box.minZ || startZ > box.maxZ) {
                return Double.POSITIVE_INFINITY;
            }
        } else {
            double t1 = (box.minZ - startZ) / velocityZ;
            double t2 = (box.maxZ - startZ) / velocityZ;
            if (t1 > t2) {
                double swap = t1;
                t1 = t2;
                t2 = swap;
            }
            if (t1 > tMin) {
                tMin = t1;
            }
            if (t2 < tMax) {
                tMax = t2;
            }
            if (tMin > tMax) {
                return Double.POSITIVE_INFINITY;
            }
        }

        if (gravity == 0.0D) {
            if (velocityY == 0.0D) {
                if (startY < box.minY || startY > box.maxY) {
                    return Double.POSITIVE_INFINITY;
                }
            } else {
                double t1 = (box.minY - startY) / velocityY;
                double t2 = (box.maxY - startY) / velocityY;
                if (t1 > t2) {
                    double swap = t1;
                    t1 = t2;
                    t2 = swap;
                }
                if (t1 > tMin) {
                    tMin = t1;
                }
                if (t2 < tMax) {
                    tMax = t2;
                }
                if (tMin > tMax) {
                    return Double.POSITIVE_INFINITY;
                }
            }
            return tMin;
        }

        double velocityYSquared = velocityY * velocityY;
        double discMin = velocityYSquared + 2.0D * gravity * (startY - box.minY);
        if (discMin < -DISCRIMINANT_EPSILON) {
            return Double.POSITIVE_INFINITY;
        }
        if (discMin < 0.0D) {
            discMin = 0.0D;
        }
        double sqrtMin = Math.sqrt(discMin);
        double enterBelow = (velocityY - sqrtMin) / gravity;
        double exitBelow = (velocityY + sqrtMin) / gravity;

        double discMax = velocityYSquared + 2.0D * gravity * (startY - box.maxY);
        if (discMax <= DISCRIMINANT_EPSILON) {
            double enter = Math.max(tMin, enterBelow);
            double exit = Math.min(tMax, exitBelow);
            return enter <= exit ? enter : Double.POSITIVE_INFINITY;
        }

        double sqrtMax = Math.sqrt(discMax);
        double enterAboveBoundary = (velocityY - sqrtMax) / gravity;
        double exitAboveBoundary = (velocityY + sqrtMax) / gravity;

        double enter = Math.max(tMin, enterBelow);
        double exit = Math.min(tMax, Math.min(exitBelow, enterAboveBoundary));
        if (enter <= exit) {
            return enter;
        }

        enter = Math.max(tMin, Math.max(enterBelow, exitAboveBoundary));
        exit = Math.min(tMax, exitBelow);
        return enter <= exit ? enter : Double.POSITIVE_INFINITY;
    }

    /**
     * Determines the bounding-box face entered at the hit point.
     *
     * @param box
     *                entity bounding box
     * @param hitX
     *                hit X coordinate
     * @param hitY
     *                hit Y coordinate
     * @param hitZ
     *                hit Z coordinate
     * @param hitTime
     *                hit time since launch
     * @return entered face, or {@code null} when starting inside the box
     */
    @Nullable private static EnumFacing sideAtEntry(AxisAlignedBB box,
                                          double hitX, double hitY, double hitZ,
                                          double hitTime) {
        if (hitTime <= 0.0D) {
            return null;
        }
        double dxMin = Math.abs(hitX - box.minX);
        double dxMax = Math.abs(hitX - box.maxX);
        double dyMin = Math.abs(hitY - box.minY);
        double dyMax = Math.abs(hitY - box.maxY);
        double dzMin = Math.abs(hitZ - box.minZ);
        double dzMax = Math.abs(hitZ - box.maxZ);

        double best = dxMin;
        EnumFacing side = EnumFacing.WEST;
        if (dxMax < best) {
            best = dxMax;
            side = EnumFacing.EAST;
        }
        if (dyMin < best) {
            best = dyMin;
            side = EnumFacing.DOWN;
        }
        if (dyMax < best) {
            best = dyMax;
            side = EnumFacing.UP;
        }
        if (dzMin < best) {
            best = dzMin;
            side = EnumFacing.NORTH;
        }
        if (dzMax < best) {
            side = EnumFacing.SOUTH;
        }
        return side;
    }

    /**
     * Computes the arc length of a constant-gravity ballistic trajectory up to the given time.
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
     * @return trajectory arc length from launch
     */
    private static double arcLength(double velocityX, double velocityY, double velocityZ,
                                    double gravity, double time) {
        return BallisticRaycaster.arcLength(velocityX, velocityY, velocityZ, gravity, time);
    }

    /**
     * Normalizes a coordinate within one axis of a bounding box and clamps it to {@code [0, 1]}.
     *
     * @param coordinate
     *                   hit coordinate along the axis
     * @param min
     *                   minimum bound of the axis
     * @param max
     *                   maximum bound of the axis
     * @return position relative to the axis bounds
     */
    private static double relativePosition(double coordinate, double min, double max) {
        double size = max - min;
        if (size <= 0.0D) {
            return 0.0D;
        }
        double value = (coordinate - min) / size;
        if (value < 0.0D) {
            return 0.0D;
        }
        if (value > 1.0D) {
            return 1.0D;
        }
        return value;
    }
}
