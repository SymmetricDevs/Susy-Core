package supersymmetry.api.raycast;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.RayTraceResult;

import org.jspecify.annotations.Nullable;

/**
 * Callback invoked when a batched {@link VoxelRaycaster} cast produces a result.
 * <p>
 * The callback receives the index of the ray in the batch arrays plus primitive hit data so callers
 * can process multiple rays without constructing {@code BlockPos}, {@code Vec3d}, or
 * {@code RayTraceResult} objects. The callback itself is allocation-free; the raycaster may still
 * allocate for non-air block hooks.
 */
@FunctionalInterface
public interface RayBatchHitConsumer {

    /**
     * Called for each result produced by a ray in a batch.
     *
     * @param rayIndex
     *                 index of the ray in the input arrays
     * @param type
     *                 result type ({@link RayTraceResult.Type#BLOCK} or
     *                 {@link RayTraceResult.Type#MISS})
     * @param blockX
     *                 hit block X coordinate
     * @param blockY
     *                 hit block Y coordinate
     * @param blockZ
     *                 hit block Z coordinate
     * @param state
     *                 block state at the hit position
     * @param side
     *                 hit face, or {@code null} when unavailable
     * @param hitX
     *                 hit position X coordinate
     * @param hitY
     *                 hit position Y coordinate
     * @param hitZ
     *                 hit position Z coordinate
     * @param distance
     *                 Euclidean distance from the ray start to the hit position, in blocks
     * @return {@code true} to continue traversal past this collision hit, {@code false} to stop
     *         the current ray immediately
     */
    boolean onHit(int rayIndex, RayTraceResult.Type type, int blockX, int blockY, int blockZ,
                  IBlockState state, @Nullable EnumFacing side, double hitX, double hitY, double hitZ,
                  double distance);
}
