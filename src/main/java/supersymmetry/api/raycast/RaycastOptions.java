package supersymmetry.api.raycast;

/**
 * Immutable options controlling a {@link VoxelRaycaster} straight-ray DDA cast.
 * The defaults mirror the vanilla {@code World#rayTraceBlocks} flags and iteration budget.
 */
public final class RaycastOptions {

    /** Default iteration budget used by vanilla {@code World#rayTraceBlocks}. */
    public static final int DEFAULT_MAX_STEPS = 200;

    /** Hard upper bound on the DDA loop budget; larger values are clamped to this limit. */
    public static final int MAX_STEPS_LIMIT = 1000;

    /** Vanilla default options: no liquid stop, no bounding-box filtering, no last uncollidable result. */
    public static final RaycastOptions DEFAULT = new RaycastOptions(false, false, false);

    /** Options matching the common projectile check: ignore blocks without a collision shape. */
    public static final RaycastOptions PROJECTILES = new RaycastOptions(false, true, false);

    private final boolean stopOnLiquid;
    private final boolean ignoreBlockWithoutBoundingBox;
    private final boolean returnLastUncollidableBlock;
    private final int maxSteps;

    /**
     * Creates options with the default vanilla step budget.
     *
     * @param stopOnLiquid
     *                                      whether liquid blocks should stop the ray
     * @param ignoreBlockWithoutBoundingBox
     *                                      whether blocks without a collision shape are skipped
     * @param returnLastUncollidableBlock
     *                                      whether the last non-collidable block is returned when
     *                                      no collision is found
     */
    public RaycastOptions(boolean stopOnLiquid, boolean ignoreBlockWithoutBoundingBox,
                          boolean returnLastUncollidableBlock) {
        this(stopOnLiquid, ignoreBlockWithoutBoundingBox, returnLastUncollidableBlock, DEFAULT_MAX_STEPS);
    }

    /**
     * Creates options with an explicit step budget.
     *
     * @param stopOnLiquid
     *                                      whether liquid blocks should stop the ray
     * @param ignoreBlockWithoutBoundingBox
     *                                      whether blocks without a collision shape are skipped
     * @param returnLastUncollidableBlock
     *                                      whether the last non-collidable block is returned when
     *                                      no collision is found
     * @param maxSteps
     *                                      DDA loop budget; the loop is inclusive to match vanilla's
     *                                      {@code while (k1-- >= 0)} with {@code k1 = 200}. Values
     *                                      above {@link #MAX_STEPS_LIMIT} are clamped to that
     *                                      limit.
     */
    public RaycastOptions(boolean stopOnLiquid, boolean ignoreBlockWithoutBoundingBox,
                          boolean returnLastUncollidableBlock, int maxSteps) {
        if (maxSteps < 0) {
            throw new IllegalArgumentException("maxSteps must be non-negative");
        }
        this.stopOnLiquid = stopOnLiquid;
        this.ignoreBlockWithoutBoundingBox = ignoreBlockWithoutBoundingBox;
        this.returnLastUncollidableBlock = returnLastUncollidableBlock;
        this.maxSteps = Math.min(maxSteps, MAX_STEPS_LIMIT);
    }

    /**
     * @return whether liquids should stop the ray
     */
    public boolean stopOnLiquid() {
        return stopOnLiquid;
    }

    /**
     * @return whether blocks without a collision bounding box are skipped
     */
    public boolean ignoreBlockWithoutBoundingBox() {
        return ignoreBlockWithoutBoundingBox;
    }

    /**
     * @return whether the last non-collidable block should be returned as a miss result
     */
    public boolean returnLastUncollidableBlock() {
        return returnLastUncollidableBlock;
    }

    /**
     * @return the DDA loop budget
     */
    public int maxSteps() {
        return maxSteps;
    }
}
