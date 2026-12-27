package supersymmetry.api.warfare.simulation.trajectory;

import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

/**
 * Ray casting helpers used by trajectory simulations to become aware of world geometry outside of
 * the simulation itself.
 * <p>
 * Both entry points are meant for the short first and last segments of a trajectory, not for
 * tracing an entire flight path. Keep the requested distances small as {@link World#rayTraceBlocks}
 * walks every block between the two endpoints and will become expensive for long rays.
 * <p>
 * The implementation deliberately computes the ray direction with primitives and lets Minecraft
 * create the {@link Vec3d} endpoints and {@link RayTraceResult}.
 * <p>
 * Block filtering uses {@code stopOnLiquid = false}, {@code ignoreBlockWithoutBoundingBox = true}
 * and {@code returnLastUncollidableBlock = false}: a projectile is stopped by solid blocks but
 * passes through liquids and non-solid blocks such as grass or torches. Change those flags in this
 * class if a different projectile behaviour is needed.
 */
public final class RayCastingHelper {

    private static final double EPSILON = 1.0E-12D;

    private RayCastingHelper() {}

    /**
     * Checks whether the first trajectory segment is clear of solid blocks.
     * <p>
     * The direction is normalised internally so that {@code distance} is measured in blocks.
     * A zero-length direction or a non-positive distance is treated as clear.
     *
     * @param world
     *                  the world to trace in
     * @param start
     *                  the start position of the segment
     * @param direction
     *                  the direction of the segment
     * @param distance
     *                  the length of the segment, in blocks
     * @return {@code true} if no solid block is hit, {@code false} otherwise
     */
    public static boolean isFirstSegmentClear(World world, Vec3d start, Vec3d direction, double distance) {
        if (start == null || direction == null) {
            return true;
        }
        return isFirstSegmentClear(world, start.x, start.y, start.z,
                direction.x, direction.y, direction.z, distance);
    }

    /**
     * Primitive-argument overload of
     * {@link #isFirstSegmentClear(World, Vec3d, Vec3d, double)}.
     */
    public static boolean isFirstSegmentClear(World world, double startX, double startY, double startZ,
                                              double directionX, double directionY, double directionZ,
                                              double distance) {
        if (world == null || distance <= 0.0D) {
            return true;
        }

        double directionLengthSq = directionX * directionX + directionY * directionY + directionZ * directionZ;
        if (directionLengthSq < EPSILON) {
            return true;
        }

        double scale = distance / Math.sqrt(directionLengthSq);
        double endX = startX + directionX * scale;
        double endY = startY + directionY * scale;
        double endZ = startZ + directionZ * scale;

        RayTraceResult hit = world.rayTraceBlocks(
                new Vec3d(startX, startY, startZ),
                new Vec3d(endX, endY, endZ),
                false, true, false);

        return hit == null || hit.typeOfHit == RayTraceResult.Type.MISS;
    }

    /**
     * Returns the actual impact position for the last trajectory segment.
     * <p>
     * The impact position is moved backwards along the final velocity by {@code length} blocks and
     * a ray of the same length is cast back towards the impact position. If that ray hits a solid
     * block, the hit position is returned; otherwise the original impact position is returned.
     * <p>
     * The velocity does not need to be normalised. A zero-length velocity or a non-positive length
     * returns the original impact position unchanged
     *
     * @param world
     *                      the world to trace in
     * @param impactPos
     *                      the impact position predicted by the trajectory
     * @param finalVelocity
     *                      the projectile velocity at {@code impactPos}
     * @param length
     *                      how far back to start the ray, and how far to cast it, in blocks
     * @return the first solid-block hit along the last segment, or {@code impactPos} if none
     */
    public static Vec3d getLastSegmentImpact(World world, Vec3d impactPos, Vec3d finalVelocity, double length) {
        return getLastSegmentImpact(world, impactPos, finalVelocity, length, length);
    }

    /**
     * Returns the actual impact position for the last trajectory segment, with independent offset
     * and ray lengths.
     * <p>
     * The ray starts at {@code impactPos - normalise(finalVelocity) * offsetLength} and travels
     * {@code rayLength} blocks along {@code finalVelocity}. Passing the same value for both lengths
     * makes the ray end exactly at {@code impactPos}.
     *
     * @param world
     *                      the world to trace in
     * @param impactPos
     *                      the impact position predicted by the trajectory
     * @param finalVelocity
     *                      the projectile velocity at {@code impactPos}
     * @param offsetLength
     *                      how far back along the velocity to start the ray, in blocks
     * @param rayLength
     *                      how far to cast the ray, in blocks
     * @return the first solid-block hit along the last segment, or {@code impactPos} if none
     */
    public static Vec3d getLastSegmentImpact(World world, Vec3d impactPos, Vec3d finalVelocity,
                                             double offsetLength, double rayLength) {
        if (impactPos == null) {
            return null;
        }
        if (finalVelocity == null) {
            return impactPos;
        }

        RayTraceResult hit = raycastLastSegment(world,
                impactPos.x, impactPos.y, impactPos.z,
                finalVelocity.x, finalVelocity.y, finalVelocity.z,
                offsetLength, rayLength);

        if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK && hit.hitVec != null) {
            return hit.hitVec;
        }
        // Returning the existing instance avoids an allocation on the common "way is clear" path.
        return impactPos;
    }

    /**
     * Primitive-argument overload of
     * {@link #getLastSegmentImpact(World, Vec3d, Vec3d, double, double)}.
     */
    public static Vec3d getLastSegmentImpact(World world, double impactX, double impactY, double impactZ,
                                             double velocityX, double velocityY, double velocityZ,
                                             double offsetLength, double rayLength) {
        RayTraceResult hit = raycastLastSegment(world,
                impactX, impactY, impactZ,
                velocityX, velocityY, velocityZ,
                offsetLength, rayLength);

        if (hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK && hit.hitVec != null) {
            return hit.hitVec;
        }
        return new Vec3d(impactX, impactY, impactZ);
    }

    /**
     * Shared last-segment trace. Returns {@code null} when there is nothing to trace.
     */
    private static RayTraceResult raycastLastSegment(World world,
                                                     double impactX, double impactY, double impactZ,
                                                     double velocityX, double velocityY, double velocityZ,
                                                     double offsetLength, double rayLength) {
        if (world == null || offsetLength <= 0.0D || rayLength <= 0.0D) {
            return null;
        }

        double velocityLengthSq = velocityX * velocityX + velocityY * velocityY + velocityZ * velocityZ;
        if (velocityLengthSq < EPSILON) {
            return null;
        }

        double invVelocityLength = 1.0D / Math.sqrt(velocityLengthSq);
        double dirX = velocityX * invVelocityLength;
        double dirY = velocityY * invVelocityLength;
        double dirZ = velocityZ * invVelocityLength;

        double startX = impactX - dirX * offsetLength;
        double startY = impactY - dirY * offsetLength;
        double startZ = impactZ - dirZ * offsetLength;
        double endX = startX + dirX * rayLength;
        double endY = startY + dirY * rayLength;
        double endZ = startZ + dirZ * rayLength;

        return world.rayTraceBlocks(
                new Vec3d(startX, startY, startZ),
                new Vec3d(endX, endY, endZ),
                false, true, false);
    }
}
