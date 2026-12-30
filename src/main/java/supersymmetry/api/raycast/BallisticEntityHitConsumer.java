package supersymmetry.api.raycast;

import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;

import org.jspecify.annotations.Nullable;

/**
 * Callback invoked when a ballistic trajectory intersects an entity bounding box.
 * <p>
 * The callback receives the trajectory state at the earliest intersection point, including the
 * time since launch, hit position, trajectory velocity, approximate arc distance, and hit position
 * normalized to the entity bounding box. Callers can use {@code relativeY} as a simple leg/head hit
 * approximation without model or pose data.
 */
@FunctionalInterface
public interface BallisticEntityHitConsumer {

    /**
     * Processes one entity intersection along a ballistic trajectory.
     *
     * @param entity
     *                  the entity that was hit
     * @param side
     *                  face of the entity bounding box that was entered, or {@code null} when
     *                  the trajectory starts inside the box or enters along a degenerate axis
     * @param time
     *                  time since launch at the hit, in seconds
     * @param hitX
     *                  hit position X coordinate
     * @param hitY
     *                  hit position Y coordinate
     * @param hitZ
     *                  hit position Z coordinate
     * @param velocityX
     *                  trajectory X velocity at the hit
     * @param velocityY
     *                  trajectory Y velocity at the hit
     * @param velocityZ
     *                  trajectory Z velocity at the hit
     * @param distance
     *                  trajectory arc length from launch to the hit, in blocks
     * @param relativeX
     *                  hit X position normalized to the entity bounding box, clamped to
     *                  {@code [0, 1]}
     * @param relativeY
     *                  hit Y position normalized to the entity bounding box, clamped to
     *                  {@code [0, 1]}; {@code 0} is the minimum Y bound and {@code 1} is the
     *                  maximum Y bound
     * @param relativeZ
     *                  hit Z position normalized to the entity bounding box, clamped to
     *                  {@code [0, 1]}
     * @param rayIndex
     *                  caller-supplied ray index metadata
     */
    void onHit(Entity entity, @Nullable EnumFacing side,
               double time, double hitX, double hitY, double hitZ,
               double velocityX, double velocityY, double velocityZ,
               double distance, double relativeX, double relativeY, double relativeZ,
               int rayIndex);
}
