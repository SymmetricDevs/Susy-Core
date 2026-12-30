package supersymmetry.api.raycast;

import net.minecraft.block.state.IBlockState;
import net.minecraft.world.World;

/**
 * Callback invoked by {@link FixedStepRaycaster} for non-air cells or samples along a ray.
 * <p>
 * Air is skipped entirely and never delivered as a candidate. The callback controls how power is
 * consumed by blocks: it receives the power incoming to the cell or sample and returns the
 * remaining power after applying its penetration or destruction rule. Returning a value less than
 * or equal to zero (or NaN) stops the ray after that callback.
 * <p>
 * In the default grouped mode, one callback covers all consecutive samples in the same non-air
 * cell; {@code sampleCount} is the number of samples and {@code firstSampleIndex} identifies the
 * first. In per-sample mode, callbacks have {@code sampleCount == 1} and are invoked once for each
 * non-air sample. A grouped callback may apply a constant per-sample cost in a tight local loop or
 * use an arbitrary custom rule based on block hardness, resistance, penetration depth, and the
 * incoming power.
 */
@FunctionalInterface
public interface FixedStepCallback {

    /**
     * Processes one non-air cell or one non-air sample.
     *
     * @param world
     *                         world being traversed, for block hooks or resistance lookups
     * @param cellX
     *                         cell X coordinate
     * @param cellY
     *                         cell Y coordinate
     * @param cellZ
     *                         cell Z coordinate
     * @param state
     *                         block state in the cell
     * @param sampleCount
     *                         number of fixed-step samples represented by this callback; always 1 in
     *                         per-sample mode
     * @param incomingPower
     *                         remaining power entering the first represented sample
     * @param stepLength
     *                         distance between consecutive samples
     * @param firstSampleIndex
     *                         zero-based sample index of the first represented sample
     * @param rayIndex
     *                         caller-supplied ray index metadata
     * @return remaining power after processing; values less than or equal to zero (or NaN) stop
     *         the ray
     */
    double onCell(World world, int cellX, int cellY, int cellZ, IBlockState state,
                  int sampleCount, double incomingPower, double stepLength, int firstSampleIndex,
                  int rayIndex);
}
