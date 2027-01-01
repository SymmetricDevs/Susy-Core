package supersymmetry.api.raycast;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.RayTraceResult;

import org.jspecify.annotations.Nullable;

/**
 * Callback invoked when {@link VoxelRaycaster} produces a result.
 * The callback receives primitive hit data so callers can inspect or collect hits without
 * constructing {@code BlockPos}, {@code Vec3d}, or {@code RayTraceResult} objects. The callback
 * itself is allocation-free; the raycaster may still allocate for non-air block hooks.
 */
@FunctionalInterface
public interface RayHitConsumer {

    /**
     * Called for each collision hit encountered and, when no callback stopped traversal, for the
     * final non-collidable block result if enabled.
     *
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
     *         immediately; the {@code rayTraceBlocks} adapters always stop at the first hit
     */
    boolean onHit(RayTraceResult.Type type, int blockX, int blockY, int blockZ, IBlockState state,
                  @Nullable EnumFacing side, double hitX, double hitY, double hitZ, double distance);
}
