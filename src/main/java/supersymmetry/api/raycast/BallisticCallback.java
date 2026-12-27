package supersymmetry.api.raycast;

import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;

/**
 * Callback invoked by {@link BallisticRaycaster} when a ballistic trajectory enters a non-air block
 * cell.
 * <p>
 * Air cells are skipped entirely and never delivered as candidates. The callback receives the
 * trajectory state at the refined cell entry point and returns {@code true} to continue traversing
 * the trajectory or {@code false} to stop immediately after this cell. Because entry points are
 * refined between samples, the reported time, position, velocity, and distance are more accurate
 * than the coarse adaptive sample that discovered the cell.
 * <p>
 * The callback may be invoked more than once for the same cell if the trajectory leaves and
 * re-enters it.
 */
@FunctionalInterface
public interface BallisticCallback {

    /**
     * Processes one non-air cell entered by a ballistic trajectory.
     *
     * @param world
     *                  world being traversed, for block hooks or lookups
     * @param cellX
     *                  cell X coordinate
     * @param cellY
     *                  cell Y coordinate
     * @param cellZ
     *                  cell Z coordinate
     * @param state
     *                  block state in the cell
     * @param time
     *                  time since launch at cell entry, in seconds
     * @param x
     *                  trajectory X coordinate at cell entry
     * @param y
     *                  trajectory Y coordinate at cell entry
     * @param z
     *                  trajectory Z coordinate at cell entry
     * @param velocityX
     *                  trajectory X velocity at cell entry
     * @param velocityY
     *                  trajectory Y velocity at cell entry
     * @param velocityZ
     *                  trajectory Z velocity at cell entry
     * @param distance
     *                  approximate trajectory arc length from launch at cell entry
     * @param rayIndex
     *                  caller-supplied ray index metadata
     * @return {@code true} to continue the trajectory, {@code false} to stop after this cell
     */
    boolean onCell(World world, int cellX, int cellY, int cellZ, IBlockState state,
                   double time, double x, double y, double z,
                   double velocityX, double velocityY, double velocityZ,
                   double distance, int rayIndex);
}
