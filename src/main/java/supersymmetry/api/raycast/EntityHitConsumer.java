package supersymmetry.api.raycast;

import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;

import org.jspecify.annotations.Nullable;

/**
 * Callback invoked when {@link EntityRaycaster} produces an entity hit.
 * <p>
 * The callback receives primitive hit data, including the hit coordinates and their position
 * relative to the entity bounding box, so callers can inspect a hit without constructing
 * {@code Vec3d} or {@code RayTraceResult} objects.
 */
@FunctionalInterface
public interface EntityHitConsumer {

    /**
     * Called once for the nearest entity intersected by a ray.
     *
     * @param entity
     *                  the entity that was hit
     * @param side
     *                  the face of the entity bounding box that was entered, or {@code null} when
     *                  the ray starts inside the box or enters along a degenerate axis
     * @param hitX
     *                  hit position X coordinate
     * @param hitY
     *                  hit position Y coordinate
     * @param hitZ
     *                  hit position Z coordinate
     * @param distance
     *                  Euclidean distance from the ray start to the hit position, in blocks
     * @param relativeX
     *                  hit X position normalized to the entity bounding box, clamped to
     *                  {@code [0, 1]}; {@code 0} is the minimum X bound and {@code 1} is the
     *                  maximum X bound
     * @param relativeY
     *                  hit Y position normalized to the entity bounding box, clamped to
     *                  {@code [0, 1]}; {@code 0} is the minimum Y bound (feet) and {@code 1} is the
     *                  maximum Y bound (top of the box)
     * @param relativeZ
     *                  hit Z position normalized to the entity bounding box, clamped to
     *                  {@code [0, 1]}; {@code 0} is the minimum Z bound and {@code 1} is the
     *                  maximum Z bound
     */
    void onHit(Entity entity, @Nullable EnumFacing side, double hitX, double hitY, double hitZ,
               double distance, double relativeX, double relativeY, double relativeZ);
}
