package supersymmetry.api.raycast;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import org.jspecify.annotations.Nullable;

/**
 * Straight-ray voxel DDA raycaster.
 * <p>
 * This is a low-allocation alternative to {@code World#rayTraceBlocks}. It walks the voxel grid
 * incrementally, avoids constructing positions or vectors during traversal, and can cache the
 * current chunk when caching is enabled. Callback mode avoids allocation for air-only casts; casts
 * that encounter non-air blocks may still allocate positions, vectors, and block-hook results. The
 * {@code rayTraceBlocks} overloads return vanilla-compatible {@link RayTraceResult} values.
 * <p>
 * All state is local to a cast, so the class is reentrant and has no shared mutable state. Each cast
 * always caches its current chunk locally for the duration of that cast. Cross-ray caching is opt-in
 * per call: callers performing bursts of casts may pass {@code useCache = true} and a caller-owned
 * {@link RaycastWorkspace} to reuse its single-chunk cache across consecutive rays. Without
 * {@code useCache}, {@code workspace} is ignored and only the per-cast chunk cache is used.
 */
public final class VoxelRaycaster {

    /** Air state used for out-of-height cells and fast-path air checks. */
    private static final IBlockState AIR_STATE = Blocks.AIR.getDefaultState();

    /** Callback that stops each cast immediately upon the first result. */
    private static final RayHitConsumer STOP_ON_HIT = (type, blockX, blockY, blockZ, state, side, hitX, hitY,
                                                       hitZ, distance) -> false;

    /**
     * Maximum number of cell visits performed by one {@link #castBlockBatch} call. Processing stops
     * early when this budget is exhausted.
     */
    public static final int MAX_BATCH_WORK = 200_000;

    private VoxelRaycaster() {}

    /**
     * Casts a straight ray using callback-style results and default options.
     *
     * @param world
     *                                      world to trace in
     * @param startX
     *                                      ray start X coordinate
     * @param startY
     *                                      ray start Y coordinate
     * @param startZ
     *                                      ray start Z coordinate
     * @param endX
     *                                      ray end X coordinate
     * @param endY
     *                                      ray end Y coordinate
     * @param endZ
     *                                      ray end Z coordinate
     * @param stopOnLiquid
     *                                      whether liquids should stop the ray
     * @param ignoreBlockWithoutBoundingBox
     *                                      whether blocks without a collision shape are ignored
     * @param returnLastUncollidableBlock
     *                                      whether the last non-collidable block is returned as a miss result
     * @param consumer
     *                                      hit callback
     * @return {@code true} if a result was delivered to the callback
     */
    public static boolean castBlock(World world, double startX, double startY, double startZ,
                                    double endX, double endY, double endZ,
                                    boolean stopOnLiquid, boolean ignoreBlockWithoutBoundingBox,
                                    boolean returnLastUncollidableBlock, RayHitConsumer consumer) {
        return castBlockInternal(world, startX, startY, startZ, endX, endY, endZ,
                stopOnLiquid, ignoreBlockWithoutBoundingBox, returnLastUncollidableBlock,
                RaycastOptions.DEFAULT_MAX_STEPS, false, null, consumer, null, null);
    }

    /**
     * Casts a straight ray using callback-style results and explicit options.
     *
     * @param world
     *                 world to trace in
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
     * @param options
     *                 cast options
     * @param consumer
     *                 hit callback
     * @return {@code true} if a result was delivered to the callback
     */
    public static boolean castBlock(World world, double startX, double startY, double startZ,
                                    double endX, double endY, double endZ, RaycastOptions options,
                                    RayHitConsumer consumer) {
        return castBlock(world, startX, startY, startZ, endX, endY, endZ, options, false, null, consumer);
    }

    /**
     * Casts a straight ray using callback-style results, explicit options, and optional caching.
     *
     * @param world
     *                  world to trace in
     * @param startX
     *                  ray start X coordinate
     * @param startY
     *                  ray start Y coordinate
     * @param startZ
     *                  ray start Z coordinate
     * @param endX
     *                  ray end X coordinate
     * @param endY
     *                  ray end Y coordinate
     * @param endZ
     *                  ray end Z coordinate
     * @param options
     *                  cast options
     * @param useCache
     *                  whether to share the chunk cache across rays; when {@code false},
     *                  {@code workspace} is ignored and only the per-cast chunk cache is used
     * @param workspace
     *                  optional per-caller chunk cache, used only when {@code useCache} is
     *                  {@code true}; may be {@code null}
     * @param consumer
     *                  hit callback
     * @return {@code true} if a result was delivered to the callback
     */
    public static boolean castBlock(World world, double startX, double startY, double startZ,
                                    double endX, double endY, double endZ, RaycastOptions options,
                                    boolean useCache, @Nullable RaycastWorkspace workspace,
                                    RayHitConsumer consumer) {
        if (options == null) {
            return false;
        }
        return castBlockInternal(world, startX, startY, startZ, endX, endY, endZ,
                options.stopOnLiquid(), options.ignoreBlockWithoutBoundingBox(),
                options.returnLastUncollidableBlock(), options.maxSteps(), useCache, workspace, consumer, null, null);
    }

    /**
     * Casts a straight ray using callback-style results and explicit options.
     *
     * @param world
     *                 world to trace in
     * @param start
     *                 ray start
     * @param end
     *                 ray end
     * @param options
     *                 cast options
     * @param consumer
     *                 hit callback
     * @return {@code true} if a result was delivered to the callback
     */
    public static boolean castBlock(World world, Vec3d start, Vec3d end, RaycastOptions options,
                                    RayHitConsumer consumer) {
        return castBlock(world, start, end, options, false, null, consumer);
    }

    /**
     * Casts a straight ray using callback-style results, explicit options, and optional caching.
     *
     * @param world
     *                  world to trace in
     * @param start
     *                  ray start
     * @param end
     *                  ray end
     * @param options
     *                  cast options
     * @param useCache
     *                  whether to share the chunk cache across rays; when {@code false},
     *                  {@code workspace} is ignored and only the per-cast chunk cache is used
     * @param workspace
     *                  optional per-caller chunk cache, used only when {@code useCache} is
     *                  {@code true}; may be {@code null}
     * @param consumer
     *                  hit callback
     * @return {@code true} if a result was delivered to the callback
     */
    public static boolean castBlock(World world, Vec3d start, Vec3d end, RaycastOptions options,
                                    boolean useCache, @Nullable RaycastWorkspace workspace,
                                    RayHitConsumer consumer) {
        if (start == null || end == null) {
            return false;
        }
        return castBlock(world, start.x, start.y, start.z, end.x, end.y, end.z, options, useCache, workspace,
                consumer);
    }

    /**
     * Casts a straight ray using callback-style results and explicit vanilla flags.
     *
     * @param world
     *                                      world to trace in
     * @param start
     *                                      ray start
     * @param end
     *                                      ray end
     * @param stopOnLiquid
     *                                      whether liquids should stop the ray
     * @param ignoreBlockWithoutBoundingBox
     *                                      whether blocks without a collision shape are ignored
     * @param returnLastUncollidableBlock
     *                                      whether the last non-collidable block is returned as a miss result
     * @param consumer
     *                                      hit callback
     * @return {@code true} if a result was delivered to the callback
     */
    public static boolean castBlock(World world, Vec3d start, Vec3d end, boolean stopOnLiquid,
                                    boolean ignoreBlockWithoutBoundingBox, boolean returnLastUncollidableBlock,
                                    RayHitConsumer consumer) {
        if (start == null || end == null) {
            return false;
        }
        return castBlock(world, start.x, start.y, start.z, end.x, end.y, end.z,
                stopOnLiquid, ignoreBlockWithoutBoundingBox, returnLastUncollidableBlock, consumer);
    }

    /**
     * Vanilla-compatible straight-ray cast with default flags.
     *
     * @param world
     *              world to trace in
     * @param start
     *              ray start
     * @param end
     *              ray end
     * @return vanilla result, or {@code null} on a miss
     */
    @Nullable public static RayTraceResult rayTraceBlocks(World world, Vec3d start, Vec3d end) {
        return rayTraceBlocks(world, start, end, false, false, false);
    }

    /**
     * Vanilla-compatible straight-ray cast with a liquid flag.
     *
     * @param world
     *                     world to trace in
     * @param start
     *                     ray start
     * @param end
     *                     ray end
     * @param stopOnLiquid
     *                     whether liquids should stop the ray
     * @return vanilla result, or {@code null} on a miss
     */
    @Nullable public static RayTraceResult rayTraceBlocks(World world, Vec3d start, Vec3d end, boolean stopOnLiquid) {
        return rayTraceBlocks(world, start, end, stopOnLiquid, false, false);
    }

    /**
     * Vanilla-compatible straight-ray cast with explicit flags.
     *
     * @param world
     *                                      world to trace in
     * @param start
     *                                      ray start
     * @param end
     *                                      ray end
     * @param stopOnLiquid
     *                                      whether liquids should stop the ray
     * @param ignoreBlockWithoutBoundingBox
     *                                      whether blocks without a collision shape are ignored
     * @param returnLastUncollidableBlock
     *                                      whether the last non-collidable block is returned as a miss result
     * @return vanilla result, or {@code null} on a miss
     */
    @Nullable public static RayTraceResult rayTraceBlocks(World world, Vec3d start, Vec3d end,
                                                boolean stopOnLiquid, boolean ignoreBlockWithoutBoundingBox,
                                                boolean returnLastUncollidableBlock) {
        if (start == null || end == null) {
            return null;
        }
        return rayTraceBlocksInternal(world, start.x, start.y, start.z, end.x, end.y, end.z,
                stopOnLiquid, ignoreBlockWithoutBoundingBox, returnLastUncollidableBlock);
    }

    /**
     * Vanilla-compatible straight-ray cast with explicit options.
     *
     * @param world
     *                world to trace in
     * @param start
     *                ray start
     * @param end
     *                ray end
     * @param options
     *                cast options
     * @return vanilla result, or {@code null} on a miss
     */
    @Nullable public static RayTraceResult rayTraceBlocks(World world, Vec3d start, Vec3d end, RaycastOptions options) {
        return rayTraceBlocks(world, start, end, options, false, null);
    }

    /**
     * Vanilla-compatible straight-ray cast with explicit options and optional caching.
     *
     * @param world
     *                  world to trace in
     * @param start
     *                  ray start
     * @param end
     *                  ray end
     * @param options
     *                  cast options
     * @param useCache
     *                  whether to share the chunk cache across rays; when {@code false},
     *                  {@code workspace} is ignored and only the per-cast chunk cache is used
     * @param workspace
     *                  optional per-caller chunk cache, used only when {@code useCache} is
     *                  {@code true}; may be {@code null}
     * @return vanilla result, or {@code null} on a miss
     */
    @Nullable public static RayTraceResult rayTraceBlocks(World world, Vec3d start, Vec3d end, RaycastOptions options,
                                                boolean useCache, @Nullable RaycastWorkspace workspace) {
        if (start == null || end == null || options == null) {
            return null;
        }
        ResultSlot resultSlot = new ResultSlot();
        boolean hit = castBlockInternal(world, start.x, start.y, start.z, end.x, end.y, end.z,
                options.stopOnLiquid(), options.ignoreBlockWithoutBoundingBox(),
                options.returnLastUncollidableBlock(), options.maxSteps(), useCache, workspace, null, resultSlot,
                null);
        return hit ? resultSlot.result : null;
    }

    /**
     * Returns whether a straight cast produces a collision result without allocating a result object.
     * <p>
     * The {@code returnLastUncollidableBlock} option is ignored because only actual collision results
     * count as hits; use {@link #rayTraceBlocks} if a final miss result is also needed.
     *
     * @param world
     *                world to trace in
     * @param start
     *                ray start
     * @param end
     *                ray end
     * @param options
     *                cast options
     * @return {@code true} if a collision result was produced
     */
    public static boolean hasBlockHit(World world, Vec3d start, Vec3d end, RaycastOptions options) {
        return hasBlockHit(world, start, end, options, false, null);
    }

    /**
     * Returns whether a straight cast produces a collision result without allocating a result object.
     * <p>
     * The {@code returnLastUncollidableBlock} option is ignored because only actual collision results
     * count as hits; use {@link #rayTraceBlocks} if a final miss result is also needed.
     *
     * @param world
     *                  world to trace in
     * @param start
     *                  ray start
     * @param end
     *                  ray end
     * @param options
     *                  cast options
     * @param useCache
     *                  whether to share the chunk cache across rays; when {@code false},
     *                  {@code workspace} is ignored and only the per-cast chunk cache is used
     * @param workspace
     *                  optional per-caller chunk cache, used only when {@code useCache} is
     *                  {@code true}; may be {@code null}
     * @return {@code true} if a collision result was produced
     */
    public static boolean hasBlockHit(World world, Vec3d start, Vec3d end, RaycastOptions options,
                                      boolean useCache, @Nullable RaycastWorkspace workspace) {
        if (world == null || start == null || end == null || options == null) {
            return false;
        }
        return castBlockInternal(world, start.x, start.y, start.z, end.x, end.y, end.z,
                options.stopOnLiquid(), options.ignoreBlockWithoutBoundingBox(), false,
                options.maxSteps(), useCache, workspace, STOP_ON_HIT, null, null);
    }

    /**
     * Returns whether there is an unobstructed line of sight between two points.
     * <p>
     * Blocks without a collision bounding box and liquids are ignored, matching the common
     * {@code rayTraceBlocks(start, end, false, true, false) == null} check.
     *
     * @param world
     *              world to trace in
     * @param start
     *              ray start
     * @param end
     *              ray end
     * @return {@code true} if no colliding block obstructs the ray
     */
    public static boolean hasLineOfSight(World world, Vec3d start, Vec3d end) {
        return hasLineOfSight(world, start, end, false, null);
    }

    /**
     * Returns whether there is an unobstructed line of sight between two points.
     * <p>
     * Blocks without a collision bounding box and liquids are ignored, matching the common
     * {@code rayTraceBlocks(start, end, false, true, false) == null} check.
     *
     * @param world
     *                  world to trace in
     * @param start
     *                  ray start
     * @param end
     *                  ray end
     * @param useCache
     *                  whether to share the chunk cache across rays; when {@code false},
     *                  {@code workspace} is ignored and only the per-cast chunk cache is used
     * @param workspace
     *                  optional per-caller chunk cache, used only when {@code useCache} is
     *                  {@code true}; may be {@code null}
     * @return {@code true} if no colliding block obstructs the ray
     */
    public static boolean hasLineOfSight(World world, Vec3d start, Vec3d end,
                                         boolean useCache, @Nullable RaycastWorkspace workspace) {
        if (world == null || start == null || end == null ||
                !Double.isFinite(start.x) || !Double.isFinite(start.y) || !Double.isFinite(start.z) ||
                !Double.isFinite(end.x) || !Double.isFinite(end.y) || !Double.isFinite(end.z)) {
            return false;
        }
        return !castBlockInternal(world, start.x, start.y, start.z, end.x, end.y, end.z,
                false, true, false, RaycastOptions.DEFAULT_MAX_STEPS, useCache, workspace, STOP_ON_HIT, null, null);
    }

    /**
     * Casts a batch of straight rays using primitive coordinate arrays and optional shared caching.
     * <p>
     * Each ray invokes {@code consumer} for its results; returning {@code false} from the consumer
     * stops that ray, while {@code true} continues traversal for that ray. Rays are cast in array
     * order. Each ray caches its current chunk locally. When {@code useCache} is {@code true}, the
     * rays also share the supplied workspace chunk cache; when {@code false}, {@code workspace} is
     * ignored. No per-ray adapter or result objects are allocated; air-only casts avoid allocation,
     * while non-air cells may still allocate positions, vectors, and block-hook results.
     * <p>
     * The batch shares a total work budget of {@link #MAX_BATCH_WORK} cell visits; processing stops
     * early if the budget is exhausted.
     *
     * @param world
     *                  world to trace in
     * @param startX
     *                  array of ray start X coordinates
     * @param startY
     *                  array of ray start Y coordinates
     * @param startZ
     *                  array of ray start Z coordinates
     * @param endX
     *                  array of ray end X coordinates
     * @param endY
     *                  array of ray end Y coordinates
     * @param endZ
     *                  array of ray end Z coordinates
     * @param offset
     *                  first array index to cast
     * @param count
     *                  number of rays to cast
     * @param options
     *                  cast options applied to every ray
     * @param useCache
     *                  whether to share the chunk cache across rays; when {@code false},
     *                  {@code workspace} is ignored
     * @param workspace
     *                  optional per-caller chunk cache shared by the batch, used only when
     *                  {@code useCache} is {@code true}; may be {@code null}
     * @param consumer
     *                  batch hit callback
     * @return the number of rays that produced a result
     */
    public static int castBlockBatch(World world,
                                     double[] startX, double[] startY, double[] startZ,
                                     double[] endX, double[] endY, double[] endZ,
                                     int offset, int count, RaycastOptions options,
                                     boolean useCache, @Nullable RaycastWorkspace workspace,
                                     RayBatchHitConsumer consumer) {
        if (world == null || options == null || consumer == null ||
                startX == null || startY == null || startZ == null ||
                endX == null || endY == null || endZ == null) {
            return 0;
        }
        int length = startX.length;
        if (startY.length != length || startZ.length != length ||
                endX.length != length || endY.length != length || endZ.length != length) {
            throw new IllegalArgumentException("All batch coordinate arrays must have the same length");
        }
        if (offset < 0 || count < 0 || offset > length - count) {
            throw new IllegalArgumentException("Invalid batch range: offset=" + offset +
                    ", count=" + count + ", length=" + length);
        }
        if (count == 0) {
            return 0;
        }

        BatchHitAdapter adapter = new BatchHitAdapter(consumer);
        WorkBudget workBudget = new WorkBudget(MAX_BATCH_WORK);
        int hits = 0;
        int end = offset + count;
        for (int i = offset; i < end; i++) {
            if (!workBudget.hasRemaining()) {
                break;
            }
            adapter.rayIndex = i;
            if (castBlockInternal(world, startX[i], startY[i], startZ[i], endX[i], endY[i], endZ[i],
                    options.stopOnLiquid(), options.ignoreBlockWithoutBoundingBox(),
                    options.returnLastUncollidableBlock(), options.maxSteps(), useCache, workspace, adapter, null,
                    workBudget)) {
                hits++;
            }
        }
        return hits;
    }

    /**
     * Shared result-mode cast with the default step budget.
     *
     * @param world
     *                                      world to trace in
     * @param startX
     *                                      ray start X coordinate
     * @param startY
     *                                      ray start Y coordinate
     * @param startZ
     *                                      ray start Z coordinate
     * @param endX
     *                                      ray end X coordinate
     * @param endY
     *                                      ray end Y coordinate
     * @param endZ
     *                                      ray end Z coordinate
     * @param stopOnLiquid
     *                                      whether liquids should stop the ray
     * @param ignoreBlockWithoutBoundingBox
     *                                      whether blocks without a collision shape are ignored
     * @param returnLastUncollidableBlock
     *                                      whether the last non-collidable block is returned as a miss result
     * @return vanilla result, or {@code null} on a miss
     */
    @Nullable private static RayTraceResult rayTraceBlocksInternal(World world, double startX, double startY, double startZ,
                                                         double endX, double endY, double endZ,
                                                         boolean stopOnLiquid, boolean ignoreBlockWithoutBoundingBox,
                                                         boolean returnLastUncollidableBlock) {
        ResultSlot resultSlot = new ResultSlot();
        boolean hit = castBlockInternal(world, startX, startY, startZ, endX, endY, endZ,
                stopOnLiquid, ignoreBlockWithoutBoundingBox, returnLastUncollidableBlock,
                RaycastOptions.DEFAULT_MAX_STEPS, false, null, null, resultSlot, null);
        return hit ? resultSlot.result : null;
    }

    /**
     * Core incremental DDA traversal. All traversal state is local to this call.
     *
     * @param world
     *                                      world to trace in
     * @param startX
     *                                      ray start X coordinate
     * @param startY
     *                                      ray start Y coordinate
     * @param startZ
     *                                      ray start Z coordinate
     * @param endX
     *                                      ray end X coordinate
     * @param endY
     *                                      ray end Y coordinate
     * @param endZ
     *                                      ray end Z coordinate
     * @param stopOnLiquid
     *                                      whether liquids should stop the ray
     * @param ignoreBlockWithoutBoundingBox
     *                                      whether blocks without a collision shape are ignored
     * @param returnLastUncollidableBlock
     *                                      whether the last non-collidable block is returned as a miss result
     * @param maxSteps
     *                                      DDA loop budget
     * @param useCache
     *                                      whether to share the chunk cache across rays; the
     *                                      current chunk is always cached locally during
     *                                      traversal
     * @param workspace
     *                                      optional per-caller chunk cache, used only when
     *                                      {@code useCache} is {@code true}
     * @param consumer
     *                                      hit callback for callback mode, or {@code null} in result mode
     * @param resultSlot
     *                                      result holder for result mode, or {@code null} in callback mode
     * @param workBudget
     *                                      optional batch cell-visit budget, or {@code null} for an
     *                                      unbudgeted single-ray cast
     * @return {@code true} if a result was delivered or captured
     */
    private static boolean castBlockInternal(World world, double startX, double startY, double startZ,
                                             double endX, double endY, double endZ,
                                             boolean stopOnLiquid, boolean ignoreBlockWithoutBoundingBox,
                                             boolean returnLastUncollidableBlock, int maxSteps,
                                             boolean useCache, @Nullable RaycastWorkspace workspace,
                                             @Nullable RayHitConsumer consumer, @Nullable ResultSlot resultSlot,
                                             @Nullable WorkBudget workBudget) {
        if (world == null || (consumer == null && resultSlot == null)) {
            return false;
        }
        if (!Double.isFinite(startX) || !Double.isFinite(startY) || !Double.isFinite(startZ) ||
                !Double.isFinite(endX) || !Double.isFinite(endY) || !Double.isFinite(endZ)) {
            return false;
        }

        int cellX = MathHelper.floor(startX);
        int cellY = MathHelper.floor(startY);
        int cellZ = MathHelper.floor(startZ);
        int targetX = MathHelper.floor(endX);
        int targetY = MathHelper.floor(endY);
        int targetZ = MathHelper.floor(endZ);

        double deltaX = endX - startX;
        double deltaY = endY - startY;
        double deltaZ = endZ - startZ;

        int stepX = deltaX > 0.0D ? 1 : (deltaX < 0.0D ? -1 : 0);
        int stepY = deltaY > 0.0D ? 1 : (deltaY < 0.0D ? -1 : 0);
        int stepZ = deltaZ > 0.0D ? 1 : (deltaZ < 0.0D ? -1 : 0);

        double tDeltaX = stepX == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0D / deltaX);
        double tDeltaY = stepY == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0D / deltaY);
        double tDeltaZ = stepZ == 0 ? Double.POSITIVE_INFINITY : Math.abs(1.0D / deltaZ);

        double tMaxX = initialTMax(startX, cellX, deltaX, stepX);
        double tMaxY = initialTMax(startY, cellY, deltaY, stepY);
        double tMaxZ = initialTMax(startZ, cellZ, deltaZ, stepZ);

        double entryX = startX;
        double entryY = startY;
        double entryZ = startZ;
        EnumFacing facing = null;

        Chunk cachedChunk = null;
        int cachedChunkX = Integer.MIN_VALUE;
        int cachedChunkZ = Integer.MIN_VALUE;
        Vec3d endVec = null;

        boolean delivered = false;
        boolean lastValid = false;
        int lastBlockX = 0;
        int lastBlockY = 0;
        int lastBlockZ = 0;
        EnumFacing lastSide = null;
        double lastHitX = 0.0D;
        double lastHitY = 0.0D;
        double lastHitZ = 0.0D;
        IBlockState lastState = null;

        boolean firstCell = true;
        int remaining = Math.min(maxSteps, RaycastOptions.MAX_STEPS_LIMIT);

        while (true) {
            if (workBudget != null && !workBudget.consume()) {
                boolean lastDelivered = deliverLast(returnLastUncollidableBlock, lastValid, lastBlockX, lastBlockY,
                        lastBlockZ, lastState, lastSide, lastHitX, lastHitY, lastHitZ,
                        startX, startY, startZ, consumer, resultSlot);
                return delivered || lastDelivered;
            }

            IBlockState state;
            if (cellY < 0 || cellY >= 256) {
                state = AIR_STATE;
            } else {
                int chunkX = cellX >> 4;
                int chunkZ = cellZ >> 4;
                if (cachedChunk == null || chunkX != cachedChunkX || chunkZ != cachedChunkZ) {
                    cachedChunk = useCache && workspace != null ?
                            workspace.getChunk(world, chunkX, chunkZ) :
                            world.getChunk(chunkX, chunkZ);
                    cachedChunkX = chunkX;
                    cachedChunkZ = chunkZ;
                }
                state = cachedChunk.getBlockState(cellX, cellY, cellZ);
            }

            if (state.getBlock() == Blocks.AIR) {
                if (!firstCell && returnLastUncollidableBlock && !ignoreBlockWithoutBoundingBox) {
                    lastValid = true;
                    lastBlockX = cellX;
                    lastBlockY = cellY;
                    lastBlockZ = cellZ;
                    lastSide = facing;
                    lastHitX = entryX;
                    lastHitY = entryY;
                    lastHitZ = entryZ;
                    lastState = state;
                }
            } else {
                BlockPos cellPos = null;
                boolean check = true;
                if (ignoreBlockWithoutBoundingBox) {
                    // Vanilla exempts portals from the bounding-box check only after the starting cell.
                    if (firstCell || state.getMaterial() != Material.PORTAL) {
                        cellPos = new BlockPos(cellX, cellY, cellZ);
                        check = state.getCollisionBoundingBox(world, cellPos) != Block.NULL_AABB;
                    }
                }

                if (check) {
                    Block block = state.getBlock();
                    if (block.canCollideCheck(state, stopOnLiquid)) {
                        if (cellPos == null) {
                            cellPos = new BlockPos(cellX, cellY, cellZ);
                        }
                        if (endVec == null) {
                            endVec = new Vec3d(endX, endY, endZ);
                        }
                        Vec3d entryVec = new Vec3d(entryX, entryY, entryZ);
                        RayTraceResult result = state.collisionRayTrace(world, cellPos, entryVec, endVec);
                        if (result != null) {
                            if (resultSlot != null) {
                                resultSlot.result = result;
                                return true;
                            }
                            Vec3d hitVec = result.hitVec != null ? result.hitVec : entryVec;
                            BlockPos resultPos = result.getBlockPos();
                            int resultX = resultPos != null ? resultPos.getX() : cellX;
                            int resultY = resultPos != null ? resultPos.getY() : cellY;
                            int resultZ = resultPos != null ? resultPos.getZ() : cellZ;
                            RayTraceResult.Type type = result.typeOfHit != null ?
                                    result.typeOfHit : RayTraceResult.Type.BLOCK;
                            EnumFacing side = result.sideHit != null ? result.sideHit : facing;
                            double distance = distance(startX, startY, startZ,
                                    hitVec.x, hitVec.y, hitVec.z);
                            delivered = true;
                            if (!consumer.onHit(type, resultX, resultY, resultZ, state, side,
                                    hitVec.x, hitVec.y, hitVec.z, distance)) {
                                return true;
                            }
                        }
                    } else if (!firstCell && returnLastUncollidableBlock) {
                        lastValid = true;
                        lastBlockX = cellX;
                        lastBlockY = cellY;
                        lastBlockZ = cellZ;
                        lastSide = facing;
                        lastHitX = entryX;
                        lastHitY = entryY;
                        lastHitZ = entryZ;
                        lastState = state;
                    }
                }
            }

            if (firstCell) {
                firstCell = false;
            }
            if (cellX == targetX && cellY == targetY && cellZ == targetZ) {
                boolean lastDelivered = deliverLast(returnLastUncollidableBlock, lastValid, lastBlockX, lastBlockY,
                        lastBlockZ, lastState, lastSide, lastHitX, lastHitY, lastHitZ,
                        startX, startY, startZ, consumer, resultSlot);
                return delivered || lastDelivered;
            }
            if (remaining < 0) {
                boolean lastDelivered = deliverLast(returnLastUncollidableBlock, lastValid, lastBlockX, lastBlockY,
                        lastBlockZ, lastState, lastSide, lastHitX, lastHitY, lastHitZ,
                        startX, startY, startZ, consumer, resultSlot);
                return delivered || lastDelivered;
            }
            remaining--;

            double minT = Math.min(tMaxX, Math.min(tMaxY, tMaxZ));
            if (!Double.isFinite(minT)) {
                boolean lastDelivered = deliverLast(returnLastUncollidableBlock, lastValid, lastBlockX, lastBlockY,
                        lastBlockZ, lastState, lastSide, lastHitX, lastHitY, lastHitZ,
                        startX, startY, startZ, consumer, resultSlot);
                return delivered || lastDelivered;
            }

            double nextEntryX;
            double nextEntryY;
            double nextEntryZ;

            if (tMaxX < tMaxY && tMaxX < tMaxZ) {
                facing = stepX > 0 ? EnumFacing.WEST : EnumFacing.EAST;
                nextEntryX = (double) cellX + (stepX > 0 ? 1.0D : 0.0D);
                nextEntryY = startY + deltaY * tMaxX;
                nextEntryZ = startZ + deltaZ * tMaxX;
                cellX += stepX;
                tMaxX += tDeltaX;
            } else if (tMaxY < tMaxZ) {
                facing = stepY > 0 ? EnumFacing.DOWN : EnumFacing.UP;
                nextEntryY = (double) cellY + (stepY > 0 ? 1.0D : 0.0D);
                nextEntryX = startX + deltaX * tMaxY;
                nextEntryZ = startZ + deltaZ * tMaxY;
                cellY += stepY;
                tMaxY += tDeltaY;
            } else {
                facing = stepZ > 0 ? EnumFacing.NORTH : EnumFacing.SOUTH;
                nextEntryZ = (double) cellZ + (stepZ > 0 ? 1.0D : 0.0D);
                nextEntryX = startX + deltaX * tMaxZ;
                nextEntryY = startY + deltaY * tMaxZ;
                cellZ += stepZ;
                tMaxZ += tDeltaZ;
            }

            entryX = nextEntryX;
            entryY = nextEntryY;
            entryZ = nextEntryZ;
        }
    }

    /**
     * Computes the initial ray parameter at which the ray leaves the starting cell along one axis.
     * The zero check mirrors vanilla's {@code == -0.0D} guard (which also matches positive zero in
     * Java numeric equality) so boundary-starting rays do not skip a cell.
     *
     * @param start
     *              start coordinate along the axis
     * @param cell
     *              starting cell coordinate along the axis
     * @param delta
     *              full ray delta along the axis
     * @param step
     *              axis step direction ({@code -1}, {@code 0}, or {@code 1})
     * @return the initial {@code tMax} value
     */
    private static double initialTMax(double start, int cell, double delta, int step) {
        double tMax;
        if (step > 0) {
            tMax = ((double) cell + 1.0D - start) / delta;
        } else if (step < 0) {
            tMax = ((double) cell - start) / delta;
        } else {
            tMax = Double.POSITIVE_INFINITY;
        }
        if (tMax == 0.0D) {
            tMax = -1.0E-4D;
        }
        return tMax;
    }

    /**
     * Delivers the final non-collidable result when enabled.
     *
     * @return {@code true} if a miss result was delivered
     */
    private static boolean deliverLast(boolean returnLastUncollidableBlock, boolean lastValid,
                                       int lastBlockX, int lastBlockY, int lastBlockZ, IBlockState lastState,
                                       EnumFacing lastSide, double lastHitX, double lastHitY, double lastHitZ,
                                       double startX, double startY, double startZ,
                                       @Nullable RayHitConsumer consumer, @Nullable ResultSlot resultSlot) {
        if (!returnLastUncollidableBlock || !lastValid) {
            return false;
        }
        if (resultSlot != null) {
            resultSlot.result = new RayTraceResult(RayTraceResult.Type.MISS,
                    new Vec3d(lastHitX, lastHitY, lastHitZ), lastSide, new BlockPos(lastBlockX, lastBlockY,
                            lastBlockZ));
            return true;
        }
        double distance = distance(startX, startY, startZ, lastHitX, lastHitY, lastHitZ);
        consumer.onHit(RayTraceResult.Type.MISS, lastBlockX, lastBlockY, lastBlockZ, lastState,
                lastSide, lastHitX, lastHitY, lastHitZ, distance);
        return true;
    }

    /**
     * Computes the Euclidean distance between two points.
     *
     * @return the distance in blocks
     */
    private static double distance(double x1, double y1, double z1, double x2, double y2, double z2) {
        double dx = x2 - x1;
        double dy = y2 - y1;
        double dz = z2 - z1;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    /**
     * Result holder used by the {@code rayTraceBlocks} adapters so vanilla hit metadata such as
     * Forge's {@code subHit} and {@code hitInfo} is preserved.
     */
    private static final class ResultSlot {

        /** Captured vanilla result, if any. */
        @Nullable private RayTraceResult result;
    }

    /**
     * Shared cell-visit budget for one batched cast call.
     */
    private static final class WorkBudget {

        /** Remaining cell visits allowed. */
        private int remaining;

        /**
         * Creates a budget with the given number of cell visits.
         *
         * @param limit
         *              maximum cell visits allowed
         */
        WorkBudget(int limit) {
            this.remaining = limit;
        }

        /**
         * Returns whether at least one cell visit remains.
         *
         * @return {@code true} if work remains
         */
        boolean hasRemaining() {
            return remaining > 0;
        }

        /**
         * Consumes one cell visit if available.
         *
         * @return {@code true} if a visit was consumed
         */
        boolean consume() {
            if (remaining <= 0) {
                return false;
            }
            remaining--;
            return true;
        }
    }

    /**
     * Bridges a batched callback to the single-ray callback interface for one batch call.
     */
    private static final class BatchHitAdapter implements RayHitConsumer {

        /** Batch callback receiving hits. */
        private final RayBatchHitConsumer consumer;
        /** Current ray index within the batch arrays. */
        private int rayIndex;

        /**
         * Creates an adapter for the given batch callback.
         *
         * @param consumer
         *                 batch callback receiving hits
         */
        BatchHitAdapter(RayBatchHitConsumer consumer) {
            this.consumer = consumer;
        }

        @Override
        public boolean onHit(RayTraceResult.Type type, int blockX, int blockY, int blockZ, IBlockState state,
                             @Nullable EnumFacing side, double hitX, double hitY, double hitZ, double distance) {
            return consumer.onHit(rayIndex, type, blockX, blockY, blockZ, state, side, hitX, hitY, hitZ,
                    distance);
        }
    }
}
