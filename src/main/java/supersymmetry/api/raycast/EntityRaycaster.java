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
 * Straight-ray entity hit testing against entity bounding boxes.
 * <p>
 * This is a low-allocation companion to {@link VoxelRaycaster} for firearms and projectile checks.
 * Only the nearest intersected entity is reported. Intersections use the entity's current
 * {@link Entity#getEntityBoundingBox() bounding box}; sub-part hitboxes, entity-part damage
 * multipliers, and game rules are left to the caller. Ties are resolved in iteration order, so the
 * first entity encountered wins when two boxes are entered at the same distance.
 * <p>
 * Hits include the hit position normalized against the entity bounding box on each axis. For
 * example, {@code relativeY == 0} is the bottom of the box (feet) and {@code relativeY == 1} is
 * the top of the box (head), which can be used as a simple hit-location approximation without
 * model or pose information.
 * <p>
 * The {@link Iterable} overloads perform no allocation beyond local primitives. The {@link World}
 * overloads build a search box and query the world's entity list, then select the nearest hit.
 */
public final class EntityRaycaster {

    /** Small expansion used to avoid missing boxes that touch the ray's bounding box. */
    private static final double EPSILON = 1.0E-7D;

    private EntityRaycaster() {}

    /**
     * Casts a ray against entities in the world, excluding one entity and applying an optional
     * filter.
     *
     * @param world
     *                 world to query
     * @param start
     *                 ray start
     * @param end
     *                 ray end
     * @param excluded
     *                 entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                 additional candidate filter, or {@code null} to accept all candidates
     * @param consumer
     *                 hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(World world, Vec3d start, Vec3d end, @Nullable Entity excluded,
                                     @Nullable Predicate<? super Entity> filter, EntityHitConsumer consumer) {
        if (start == null || end == null) {
            return false;
        }
        return castEntity(world, start.x, start.y, start.z, end.x, end.y, end.z, excluded, filter, consumer);
    }

    /**
     * Casts a ray against entities in the world without an exclusion or filter.
     *
     * @param world
     *                 world to query
     * @param start
     *                 ray start
     * @param end
     *                 ray end
     * @param consumer
     *                 hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(World world, Vec3d start, Vec3d end, EntityHitConsumer consumer) {
        return castEntity(world, start, end, null, null, consumer);
    }

    /**
     * Casts a ray against entities in the world using primitive coordinates.
     *
     * @param world
     *                 world to query
     * @param startX
     *                 ray start X coordinate
     * @param startY
     *                 ray start Y coordinate
     * @param startZ
     *                 ray start Z coordinate
     * @param endX
     *                 ray end X coordinate
     * @param endY
     *                 ray end Y coordinate
     * @param endZ
     *                 ray end Z coordinate
     * @param excluded
     *                 entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                 additional candidate filter, or {@code null} to accept all candidates
     * @param consumer
     *                 hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(World world, double startX, double startY, double startZ,
                                     double endX, double endY, double endZ,
                                     @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                     EntityHitConsumer consumer) {
        if (world == null || consumer == null || !isFinite(startX, startY, startZ, endX, endY, endZ)) {
            return false;
        }
        AxisAlignedBB searchBox = new AxisAlignedBB(
                Math.min(startX, endX) - EPSILON, Math.min(startY, endY) - EPSILON,
                Math.min(startZ, endZ) - EPSILON, Math.max(startX, endX) + EPSILON,
                Math.max(startY, endY) + EPSILON, Math.max(startZ, endZ) + EPSILON);
        com.google.common.base.Predicate<Entity> guavaFilter = filter == null ? null : filter::test;
        List<Entity> candidates = world.getEntitiesInAABBexcluding(excluded, searchBox, guavaFilter);
        return castEntity(candidates, startX, startY, startZ, endX, endY, endZ, consumer);
    }

    /**
     * Casts a ray against a caller-provided collection of candidate entities.
     *
     * @param candidates
     *                   candidate entities to test
     * @param start
     *                   ray start
     * @param end
     *                   ray end
     * @param consumer
     *                   hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(Iterable<? extends Entity> candidates, Vec3d start, Vec3d end,
                                     EntityHitConsumer consumer) {
        if (start == null || end == null) {
            return false;
        }
        return castEntity(candidates, start.x, start.y, start.z, end.x, end.y, end.z, consumer);
    }

    /**
     * Casts a ray against a caller-provided collection of candidate entities using primitive
     * coordinates. This overload performs no allocation beyond local primitives.
     *
     * @param candidates
     *                   candidate entities to test
     * @param startX
     *                   ray start X coordinate
     * @param startY
     *                   ray start Y coordinate
     * @param startZ
     *                   ray start Z coordinate
     * @param endX
     *                   ray end X coordinate
     * @param endY
     *                   ray end Y coordinate
     * @param endZ
     *                   ray end Z coordinate
     * @param consumer
     *                   hit callback
     * @return {@code true} if an entity was hit
     */
    public static boolean castEntity(Iterable<? extends Entity> candidates,
                                     double startX, double startY, double startZ,
                                     double endX, double endY, double endZ, EntityHitConsumer consumer) {
        if (candidates == null || consumer == null || !isFinite(startX, startY, startZ, endX, endY, endZ)) {
            return false;
        }

        double deltaX = endX - startX;
        double deltaY = endY - startY;
        double deltaZ = endZ - startZ;

        double bestT = Double.POSITIVE_INFINITY;
        Entity bestEntity = null;
        EnumFacing bestSide = null;

        for (Entity entity : candidates) {
            if (entity == null) {
                continue;
            }
            AxisAlignedBB box = entity.getEntityBoundingBox();
            if (box == null) {
                continue;
            }

            double tEnter = 0.0D;
            double tExit = 1.0D;
            EnumFacing side = null;

            if (deltaX == 0.0D) {
                if (startX < box.minX || startX > box.maxX) {
                    continue;
                }
            } else {
                double invX = 1.0D / deltaX;
                double t1 = (box.minX - startX) * invX;
                double t2 = (box.maxX - startX) * invX;
                if (t1 > t2) {
                    double swap = t1;
                    t1 = t2;
                    t2 = swap;
                }
                if (t1 > tEnter) {
                    tEnter = t1;
                    side = deltaX > 0.0D ? EnumFacing.WEST : EnumFacing.EAST;
                }
                if (t2 < tExit) {
                    tExit = t2;
                }
                if (tEnter > tExit) {
                    continue;
                }
            }

            if (deltaY == 0.0D) {
                if (startY < box.minY || startY > box.maxY) {
                    continue;
                }
            } else {
                double invY = 1.0D / deltaY;
                double t1 = (box.minY - startY) * invY;
                double t2 = (box.maxY - startY) * invY;
                if (t1 > t2) {
                    double swap = t1;
                    t1 = t2;
                    t2 = swap;
                }
                if (t1 > tEnter) {
                    tEnter = t1;
                    side = deltaY > 0.0D ? EnumFacing.DOWN : EnumFacing.UP;
                }
                if (t2 < tExit) {
                    tExit = t2;
                }
                if (tEnter > tExit) {
                    continue;
                }
            }

            if (deltaZ == 0.0D) {
                if (startZ < box.minZ || startZ > box.maxZ) {
                    continue;
                }
            } else {
                double invZ = 1.0D / deltaZ;
                double t1 = (box.minZ - startZ) * invZ;
                double t2 = (box.maxZ - startZ) * invZ;
                if (t1 > t2) {
                    double swap = t1;
                    t1 = t2;
                    t2 = swap;
                }
                if (t1 > tEnter) {
                    tEnter = t1;
                    side = deltaZ > 0.0D ? EnumFacing.NORTH : EnumFacing.SOUTH;
                }
                if (t2 < tExit) {
                    tExit = t2;
                }
                if (tEnter > tExit) {
                    continue;
                }
            }

            if (tEnter < bestT) {
                bestT = tEnter;
                bestEntity = entity;
                bestSide = side;
            }
        }

        if (bestEntity == null) {
            return false;
        }

        double hitX = startX + deltaX * bestT;
        double hitY = startY + deltaY * bestT;
        double hitZ = startZ + deltaZ * bestT;
        double dx = hitX - startX;
        double dy = hitY - startY;
        double dz = hitZ - startZ;
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        AxisAlignedBB box = bestEntity.getEntityBoundingBox();

        consumer.onHit(bestEntity, bestSide, hitX, hitY, hitZ, distance,
                relativePosition(hitX, box.minX, box.maxX),
                relativePosition(hitY, box.minY, box.maxY),
                relativePosition(hitZ, box.minZ, box.maxZ));
        return true;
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

    /**
     * Returns whether all six ray coordinates are finite numbers.
     */
    private static boolean isFinite(double startX, double startY, double startZ,
                                    double endX, double endY, double endZ) {
        return Double.isFinite(startX) && Double.isFinite(startY) && Double.isFinite(startZ) &&
                Double.isFinite(endX) && Double.isFinite(endY) && Double.isFinite(endZ);
    }
}
