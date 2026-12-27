package supersymmetry.api.raycast;

import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import org.jspecify.annotations.Nullable;

/**
 * Combined ballistic block-and-entity hit testing for shots, with optional trajectory path
 * recording.
 * <p>
 * This helper combines {@link BallisticRaycaster} block traversal with
 * {@link BallisticEntityRaycaster} entity hit testing and can fill a caller-owned
 * {@link BallisticPath} in the same call. It reports only the nearest result across the performed
 * casts: the block consumer for the first non-air cell entered, or the entity consumer for the
 * nearest entity. Blocks win ties when a block and an entity are hit at the same time.
 * <p>
 * When a block traversal is performed (that is, when a path or block consumer is supplied), the
 * path ends at the first non-air cell entry or at the configured trajectory limit, and entities
 * behind that block are not reported. If only an entity consumer is supplied and no path is
 * requested, block traversal is skipped and the entity cast is limited only by the trajectory
 * options.
 * <p>
 * The helper allocates one small result holder per call; the {@link World} overloads also perform
 * the normal world entity query. For high-frequency bursts, prefer the overloads taking a
 * caller-owned candidate collection and a {@link RaycastWorkspace} where applicable.
 */
public final class BallisticShotRaycaster {

    private BallisticShotRaycaster() {}

    /**
     * Casts a ballistic shot using vectors without cross-ray chunk caching.
     *
     * @param world
     *                       world to trace in
     * @param start
     *                       launch position
     * @param velocity
     *                       initial velocity
     * @param gravity
     *                       downward gravitational acceleration magnitude; must be finite and
     *                       non-negative
     * @param options
     *                       trajectory limits
     * @param excluded
     *                       entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                       additional entity candidate filter, or {@code null}
     * @param path
     *                       optional caller-owned path buffer to clear and fill, or {@code null}
     * @param blockConsumer
     *                       consumer for the first block hit, or {@code null}
     * @param entityConsumer
     *                       consumer for the nearest entity hit, or {@code null}
     * @return {@code true} if a block or entity hit was found by the performed casts
     */
    public static boolean castShot(World world, Vec3d start, Vec3d velocity, double gravity,
                                   BallisticOptions options, @Nullable Entity excluded,
                                   @Nullable Predicate<? super Entity> filter,
                                   @Nullable BallisticPath path,
                                   @Nullable BallisticCallback blockConsumer,
                                   @Nullable BallisticEntityHitConsumer entityConsumer) {
        if (start == null || velocity == null) {
            if (path != null) {
                path.clear();
            }
            return false;
        }
        return castShot(world, start.x, start.y, start.z, velocity.x, velocity.y, velocity.z, gravity,
                options, false, null, excluded, filter, path, 0, blockConsumer, entityConsumer);
    }

    /**
     * Casts a ballistic shot using primitive coordinates without cross-ray chunk caching.
     *
     * @param world
     *                       world to trace in
     * @param startX
     *                       launch X coordinate
     * @param startY
     *                       launch Y coordinate
     * @param startZ
     *                       launch Z coordinate
     * @param velocityX
     *                       initial X velocity
     * @param velocityY
     *                       initial Y velocity
     * @param velocityZ
     *                       initial Z velocity
     * @param gravity
     *                       downward gravitational acceleration magnitude; must be finite and
     *                       non-negative
     * @param options
     *                       trajectory limits
     * @param excluded
     *                       entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                       additional entity candidate filter, or {@code null}
     * @param path
     *                       optional caller-owned path buffer to clear and fill, or {@code null}
     * @param blockConsumer
     *                       consumer for the first block hit, or {@code null}
     * @param entityConsumer
     *                       consumer for the nearest entity hit, or {@code null}
     * @return {@code true} if a block or entity hit was found by the performed casts
     */
    public static boolean castShot(World world, double startX, double startY, double startZ,
                                   double velocityX, double velocityY, double velocityZ,
                                   double gravity, BallisticOptions options,
                                   @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                   @Nullable BallisticPath path,
                                   @Nullable BallisticCallback blockConsumer,
                                   @Nullable BallisticEntityHitConsumer entityConsumer) {
        return castShot(world, startX, startY, startZ, velocityX, velocityY, velocityZ, gravity,
                options, false, null, excluded, filter, path, 0, blockConsumer, entityConsumer);
    }

    /**
     * Casts a ballistic shot with explicit caching, optional path recording, and ray metadata.
     *
     * @param world
     *                       world to trace in
     * @param startX
     *                       launch X coordinate
     * @param startY
     *                       launch Y coordinate
     * @param startZ
     *                       launch Z coordinate
     * @param velocityX
     *                       initial X velocity
     * @param velocityY
     *                       initial Y velocity
     * @param velocityZ
     *                       initial Z velocity
     * @param gravity
     *                       downward gravitational acceleration magnitude; must be finite and
     *                       non-negative
     * @param options
     *                       trajectory limits
     * @param useCache
     *                       whether to share the chunk cache across casts; when {@code false},
     *                       {@code workspace} is ignored
     * @param workspace
     *                       optional per-caller chunk cache, used when {@code useCache} is
     *                       {@code true}
     * @param excluded
     *                       entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                       additional entity candidate filter, or {@code null}
     * @param path
     *                       optional caller-owned path buffer to clear and fill, or {@code null}
     * @param rayIndex
     *                       caller-supplied ray index passed to callbacks
     * @param blockConsumer
     *                       consumer for the first block hit, or {@code null}
     * @param entityConsumer
     *                       consumer for the nearest entity hit, or {@code null}
     * @return {@code true} if a block or entity hit was found by the performed casts
     */
    public static boolean castShot(World world, double startX, double startY, double startZ,
                                   double velocityX, double velocityY, double velocityZ,
                                   double gravity, BallisticOptions options,
                                   boolean useCache, @Nullable RaycastWorkspace workspace,
                                   @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                   @Nullable BallisticPath path, int rayIndex,
                                   @Nullable BallisticCallback blockConsumer,
                                   @Nullable BallisticEntityHitConsumer entityConsumer) {
        return castShotInternal(world, startX, startY, startZ, velocityX, velocityY, velocityZ,
                gravity, options, useCache, workspace, excluded, filter, null, path, rayIndex,
                blockConsumer, entityConsumer);
    }

    /**
     * Casts a ballistic shot against a caller-provided collection of entity candidates and records
     * its path in one call.
     *
     * @param world
     *                       world to trace in
     * @param startX
     *                       launch X coordinate
     * @param startY
     *                       launch Y coordinate
     * @param startZ
     *                       launch Z coordinate
     * @param velocityX
     *                       initial X velocity
     * @param velocityY
     *                       initial Y velocity
     * @param velocityZ
     *                       initial Z velocity
     * @param gravity
     *                       downward gravitational acceleration magnitude; must be finite and
     *                       non-negative
     * @param options
     *                       trajectory limits
     * @param candidates
     *                       candidate entities to test against the trajectory
     * @param path
     *                       optional caller-owned path buffer to clear and fill, or {@code null}
     * @param blockConsumer
     *                       consumer for the first block hit, or {@code null}
     * @param entityConsumer
     *                       consumer for the nearest entity hit, or {@code null}
     * @return {@code true} if a block or entity hit was found by the performed casts
     */
    public static boolean castShot(World world, double startX, double startY, double startZ,
                                   double velocityX, double velocityY, double velocityZ,
                                   double gravity, BallisticOptions options,
                                   Iterable<? extends Entity> candidates,
                                   @Nullable BallisticPath path,
                                   @Nullable BallisticCallback blockConsumer,
                                   @Nullable BallisticEntityHitConsumer entityConsumer) {
        return castShotInternal(world, startX, startY, startZ, velocityX, velocityY, velocityZ,
                gravity, options, false, null, null, null, candidates, path, 0,
                blockConsumer, entityConsumer);
    }

    /**
     * Shared ballistic shot implementation.
     */
    private static boolean castShotInternal(World world, double startX, double startY, double startZ,
                                            double velocityX, double velocityY, double velocityZ,
                                            double gravity, @Nullable BallisticOptions options,
                                            boolean useCache, @Nullable RaycastWorkspace workspace,
                                            @Nullable Entity excluded,
                                            @Nullable Predicate<? super Entity> filter,
                                            @Nullable Iterable<? extends Entity> candidates,
                                            @Nullable BallisticPath path, int rayIndex,
                                            @Nullable BallisticCallback blockConsumer,
                                            @Nullable BallisticEntityHitConsumer entityConsumer) {
        if (world == null || options == null ||
                (path == null && blockConsumer == null && entityConsumer == null) ||
                !Double.isFinite(startX) || !Double.isFinite(startY) || !Double.isFinite(startZ) ||
                !Double.isFinite(velocityX) || !Double.isFinite(velocityY) ||
                !Double.isFinite(velocityZ) || !Double.isFinite(gravity) || gravity < 0.0D) {
            if (path != null) {
                path.clear();
            }
            return false;
        }

        ShotHitData data = new ShotHitData();
        boolean traverseBlocks = path != null || blockConsumer != null;
        double trajectoryEndTime = Double.POSITIVE_INFINITY;
        if (traverseBlocks) {
            BallisticRaycaster.castInternal(world, startX, startY, startZ,
                    velocityX, velocityY, velocityZ, gravity, options, useCache, workspace,
                    path, rayIndex, data);
            trajectoryEndTime = data.hasBlock ? data.blockTime :
                    BallisticRaycaster.computeEndTime(velocityX, velocityY, velocityZ, gravity, options);
        } else {
            trajectoryEndTime = BallisticRaycaster.computeEndTime(velocityX, velocityY, velocityZ,
                    gravity, options);
        }

        if (entityConsumer != null) {
            if (candidates != null) {
                BallisticEntityRaycaster.castEntityLimit(candidates, startX, startY, startZ,
                        velocityX, velocityY, velocityZ, gravity, options, trajectoryEndTime,
                        rayIndex, data);
            } else {
                BallisticEntityRaycaster.castEntityLimit(world, startX, startY, startZ,
                        velocityX, velocityY, velocityZ, gravity, options, excluded, filter,
                        trajectoryEndTime, rayIndex, data);
            }
        }

        boolean blockWins = data.hasBlock &&
                (!data.hasEntity || data.blockTime <= data.entityTime);
        if (blockWins) {
            if (blockConsumer != null) {
                blockConsumer.onCell(world, data.blockX, data.blockY, data.blockZ, data.blockState,
                        data.blockTime, data.blockHitX, data.blockHitY, data.blockHitZ,
                        data.blockVelocityX, data.blockVelocityY, data.blockVelocityZ,
                        data.blockDistance, rayIndex);
            }
            return true;
        }
        if (data.hasEntity && entityConsumer != null) {
            entityConsumer.onHit(data.entity, data.entitySide, data.entityTime,
                    data.entityHitX, data.entityHitY, data.entityHitZ,
                    data.entityVelocityX, data.entityVelocityY, data.entityVelocityZ,
                    data.entityDistance, data.relativeX, data.relativeY, data.relativeZ,
                    rayIndex);
            return true;
        }
        return data.hasBlock || data.hasEntity;
    }

    /**
     * Records the first block hit and nearest entity hit for one ballistic shot.
     */
    private static final class ShotHitData implements BallisticCallback, BallisticEntityHitConsumer {

        private boolean hasBlock;
        private int blockX;
        private int blockY;
        private int blockZ;
        private IBlockState blockState;
        private double blockTime;
        private double blockHitX;
        private double blockHitY;
        private double blockHitZ;
        private double blockVelocityX;
        private double blockVelocityY;
        private double blockVelocityZ;
        private double blockDistance;

        private boolean hasEntity;
        private Entity entity;
        @Nullable private EnumFacing entitySide;
        private double entityTime;
        private double entityHitX;
        private double entityHitY;
        private double entityHitZ;
        private double entityVelocityX;
        private double entityVelocityY;
        private double entityVelocityZ;
        private double entityDistance;
        private double relativeX;
        private double relativeY;
        private double relativeZ;

        @Override
        public boolean onCell(World world, int cellX, int cellY, int cellZ, IBlockState state,
                              double time, double x, double y, double z,
                              double velocityX, double velocityY, double velocityZ,
                              double distance, int rayIndex) {
            if (!hasBlock) {
                hasBlock = true;
                blockX = cellX;
                blockY = cellY;
                blockZ = cellZ;
                blockState = state;
                blockTime = time;
                blockHitX = x;
                blockHitY = y;
                blockHitZ = z;
                blockVelocityX = velocityX;
                blockVelocityY = velocityY;
                blockVelocityZ = velocityZ;
                blockDistance = distance;
            }
            return false;
        }

        @Override
        public void onHit(Entity entity, @Nullable EnumFacing side,
                          double time, double hitX, double hitY, double hitZ,
                          double velocityX, double velocityY, double velocityZ,
                          double distance, double relativeX, double relativeY, double relativeZ,
                          int rayIndex) {
            hasEntity = true;
            this.entity = entity;
            entitySide = side;
            entityTime = time;
            entityHitX = hitX;
            entityHitY = hitY;
            entityHitZ = hitZ;
            entityVelocityX = velocityX;
            entityVelocityY = velocityY;
            entityVelocityZ = velocityZ;
            entityDistance = distance;
            this.relativeX = relativeX;
            this.relativeY = relativeY;
            this.relativeZ = relativeZ;
        }
    }
}
