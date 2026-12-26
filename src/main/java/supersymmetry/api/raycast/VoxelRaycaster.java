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
 * incrementally, avoids constructing positions or vectors during traversal, and caches the current
 * chunk. Callback mode allocates nothing on the hot path for air-only casts; the
 * {@code rayTraceBlocks} overloads return vanilla-compatible {@link RayTraceResult} values.
 * <p>
 * All state is local to a cast, so the class is reentrant and has no shared mutable state
 */
public final class VoxelRaycaster {

    /** Air state used for out-of-height cells and fast-path air checks. */
    private static final IBlockState AIR_STATE = Blocks.AIR.getDefaultState();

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
                RaycastOptions.DEFAULT_MAX_STEPS, consumer, null);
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
        if (options == null) {
            return false;
        }
        return castBlockInternal(world, startX, startY, startZ, endX, endY, endZ,
                options.stopOnLiquid(), options.ignoreBlockWithoutBoundingBox(),
                options.returnLastUncollidableBlock(), options.maxSteps(), consumer, null);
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
        if (start == null || end == null) {
            return false;
        }
        return castBlock(world, start.x, start.y, start.z, end.x, end.y, end.z, options, consumer);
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
        if (start == null || end == null || options == null) {
            return null;
        }
        ResultSlot resultSlot = new ResultSlot();
        boolean hit = castBlockInternal(world, start.x, start.y, start.z, end.x, end.y, end.z,
                options.stopOnLiquid(), options.ignoreBlockWithoutBoundingBox(),
                options.returnLastUncollidableBlock(), options.maxSteps(), null, resultSlot);
        return hit ? resultSlot.result : null;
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
                RaycastOptions.DEFAULT_MAX_STEPS, null, resultSlot);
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
     * @param consumer
     *                                      hit callback for callback mode, or {@code null} in result mode
     * @param resultSlot
     *                                      result holder for result mode, or {@code null} in callback mode
     * @return {@code true} if a result was delivered or captured
     */
    private static boolean castBlockInternal(World world, double startX, double startY, double startZ,
                                             double endX, double endY, double endZ,
                                             boolean stopOnLiquid, boolean ignoreBlockWithoutBoundingBox,
                                             boolean returnLastUncollidableBlock, int maxSteps,
                                             @Nullable RayHitConsumer consumer, @Nullable ResultSlot resultSlot) {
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
        int remaining = maxSteps;

        while (true) {
            IBlockState state;
            if (cellY < 0 || cellY >= 256) {
                state = AIR_STATE;
            } else {
                int chunkX = cellX >> 4;
                int chunkZ = cellZ >> 4;
                if (cachedChunk == null || chunkX != cachedChunkX || chunkZ != cachedChunkZ) {
                    cachedChunk = world.getChunk(chunkX, chunkZ);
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
}
