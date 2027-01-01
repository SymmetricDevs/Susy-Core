package supersymmetry.api.raycast;

import java.util.function.Predicate;

import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import org.jspecify.annotations.Nullable;

/**
 * Combined block-and-entity straight-ray hit testing for shots.
 * <p>
 * This is a convenience facade over {@link VoxelRaycaster} and {@link EntityRaycaster}. It casts
 * the ray against blocks and entities and invokes exactly one consumer for the nearest result: the
 * block consumer for a collision hit or the entity consumer for an entity hit. Blocks win ties when
 * a block and an entity are hit at the same distance.
 * <p>
 * Only collision-type block results participate in the comparison; a non-collidable {@code MISS}
 * result from {@link RaycastOptions#returnLastUncollidableBlock()} is not returned by this helper.
 * If only one consumer is supplied, only that kind of cast is performed.
 * <p>
 * The helper allocates one small result holder per call; the {@link World} overloads also perform
 * the normal world entity query. For high-frequency bursts, prefer the overloads taking a
 * caller-owned candidate collection and a {@link RaycastWorkspace} where applicable.
 */
public final class ShotRaycaster {

    private ShotRaycaster() {}

    /**
     * Casts a shot using vector endpoints, excluding one entity and applying an optional filter.
     *
     * @param world
     *                       world to trace in
     * @param start
     *                       ray start
     * @param end
     *                       ray end
     * @param options
     *                       block cast options
     * @param excluded
     *                       entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                       additional entity candidate filter, or {@code null}
     * @param blockConsumer
     *                       consumer for a block hit, or {@code null} to skip block casting
     * @param entityConsumer
     *                       consumer for an entity hit, or {@code null} to skip entity casting
     * @return {@code true} if a block or entity hit was delivered
     */
    public static boolean castShot(World world, Vec3d start, Vec3d end, RaycastOptions options,
                                   @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                   @Nullable RayHitConsumer blockConsumer,
                                   @Nullable EntityHitConsumer entityConsumer) {
        if (start == null || end == null) {
            return false;
        }
        return castShot(world, start.x, start.y, start.z, end.x, end.y, end.z, options,
                false, null, excluded, filter, blockConsumer, entityConsumer);
    }

    /**
     * Casts a shot using vector endpoints without an excluded entity or filter.
     *
     * @param world
     *                       world to trace in
     * @param start
     *                       ray start
     * @param end
     *                       ray end
     * @param options
     *                       block cast options
     * @param blockConsumer
     *                       consumer for a block hit, or {@code null} to skip block casting
     * @param entityConsumer
     *                       consumer for an entity hit, or {@code null} to skip entity casting
     * @return {@code true} if a block or entity hit was delivered
     */
    public static boolean castShot(World world, Vec3d start, Vec3d end, RaycastOptions options,
                                   @Nullable RayHitConsumer blockConsumer,
                                   @Nullable EntityHitConsumer entityConsumer) {
        return castShot(world, start, end, options, null, null, blockConsumer, entityConsumer);
    }

    /**
     * Casts a shot using primitive coordinates.
     *
     * @param world
     *                       world to trace in
     * @param startX
     *                       ray start X coordinate
     * @param startY
     *                       ray start Y coordinate
     * @param startZ
     *                       ray start Z coordinate
     * @param endX
     *                       ray end X coordinate
     * @param endY
     *                       ray end Y coordinate
     * @param endZ
     *                       ray end Z coordinate
     * @param options
     *                       block cast options
     * @param excluded
     *                       entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                       additional entity candidate filter, or {@code null}
     * @param blockConsumer
     *                       consumer for a block hit, or {@code null} to skip block casting
     * @param entityConsumer
     *                       consumer for an entity hit, or {@code null} to skip entity casting
     * @return {@code true} if a block or entity hit was delivered
     */
    public static boolean castShot(World world, double startX, double startY, double startZ,
                                   double endX, double endY, double endZ, RaycastOptions options,
                                   @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                   @Nullable RayHitConsumer blockConsumer,
                                   @Nullable EntityHitConsumer entityConsumer) {
        return castShot(world, startX, startY, startZ, endX, endY, endZ, options,
                false, null, excluded, filter, blockConsumer, entityConsumer);
    }

    /**
     * Casts a shot using primitive coordinates with optional cross-ray chunk caching.
     *
     * @param world
     *                       world to trace in
     * @param startX
     *                       ray start X coordinate
     * @param startY
     *                       ray start Y coordinate
     * @param startZ
     *                       ray start Z coordinate
     * @param endX
     *                       ray end X coordinate
     * @param endY
     *                       ray end Y coordinate
     * @param endZ
     *                       ray end Z coordinate
     * @param options
     *                       block cast options
     * @param useCache
     *                       whether to share the chunk cache across rays; when {@code false},
     *                       {@code workspace} is ignored
     * @param workspace
     *                       optional per-caller chunk cache, used when {@code useCache} is {@code true}
     * @param excluded
     *                       entity to ignore, typically the shooter, or {@code null}
     * @param filter
     *                       additional entity candidate filter, or {@code null}
     * @param blockConsumer
     *                       consumer for a block hit, or {@code null} to skip block casting
     * @param entityConsumer
     *                       consumer for an entity hit, or {@code null} to skip entity casting
     * @return {@code true} if a block or entity hit was delivered
     */
    public static boolean castShot(World world, double startX, double startY, double startZ,
                                   double endX, double endY, double endZ, RaycastOptions options,
                                   boolean useCache, @Nullable RaycastWorkspace workspace,
                                   @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                   @Nullable RayHitConsumer blockConsumer,
                                   @Nullable EntityHitConsumer entityConsumer) {
        return castShotInternal(world, startX, startY, startZ, endX, endY, endZ, options,
                useCache, workspace, excluded, filter, null, blockConsumer, entityConsumer);
    }

    /**
     * Casts a shot against a caller-provided collection of entity candidates.
     *
     * @param world
     *                       world to trace in
     * @param start
     *                       ray start
     * @param end
     *                       ray end
     * @param options
     *                       block cast options
     * @param candidates
     *                       candidate entities to test against the ray
     * @param blockConsumer
     *                       consumer for a block hit, or {@code null} to skip block casting
     * @param entityConsumer
     *                       consumer for an entity hit, or {@code null} to skip entity casting
     * @return {@code true} if a block or entity hit was delivered
     */
    public static boolean castShot(World world, Vec3d start, Vec3d end, RaycastOptions options,
                                   Iterable<? extends Entity> candidates,
                                   @Nullable RayHitConsumer blockConsumer,
                                   @Nullable EntityHitConsumer entityConsumer) {
        if (start == null || end == null) {
            return false;
        }
        return castShotInternal(world, start.x, start.y, start.z, end.x, end.y, end.z, options,
                false, null, null, null, candidates, blockConsumer, entityConsumer);
    }

    /**
     * Casts a shot against a caller-provided collection of entity candidates using primitive
     * coordinates.
     *
     * @param world
     *                       world to trace in
     * @param startX
     *                       ray start X coordinate
     * @param startY
     *                       ray start Y coordinate
     * @param startZ
     *                       ray start Z coordinate
     * @param endX
     *                       ray end X coordinate
     * @param endY
     *                       ray end Y coordinate
     * @param endZ
     *                       ray end Z coordinate
     * @param options
     *                       block cast options
     * @param candidates
     *                       candidate entities to test against the ray
     * @param blockConsumer
     *                       consumer for a block hit, or {@code null} to skip block casting
     * @param entityConsumer
     *                       consumer for an entity hit, or {@code null} to skip entity casting
     * @return {@code true} if a block or entity hit was delivered
     */
    public static boolean castShot(World world, double startX, double startY, double startZ,
                                   double endX, double endY, double endZ, RaycastOptions options,
                                   Iterable<? extends Entity> candidates,
                                   @Nullable RayHitConsumer blockConsumer,
                                   @Nullable EntityHitConsumer entityConsumer) {
        return castShotInternal(world, startX, startY, startZ, endX, endY, endZ, options,
                false, null, null, null, candidates, blockConsumer, entityConsumer);
    }

    /**
     * Shared shot cast implementation.
     */
    private static boolean castShotInternal(World world, double startX, double startY, double startZ,
                                            double endX, double endY, double endZ, RaycastOptions options,
                                            boolean useCache, @Nullable RaycastWorkspace workspace,
                                            @Nullable Entity excluded, @Nullable Predicate<? super Entity> filter,
                                            @Nullable Iterable<? extends Entity> candidates,
                                            @Nullable RayHitConsumer blockConsumer,
                                            @Nullable EntityHitConsumer entityConsumer) {
        if (world == null || options == null || (blockConsumer == null && entityConsumer == null) ||
                !isFinite(startX, startY, startZ, endX, endY, endZ)) {
            return false;
        }

        ShotHitData data = new ShotHitData();
        if (blockConsumer != null) {
            VoxelRaycaster.castBlock(world, startX, startY, startZ, endX, endY, endZ, options,
                    useCache, workspace, data);
        }
        if (entityConsumer != null) {
            if (candidates != null) {
                EntityRaycaster.castEntity(candidates, startX, startY, startZ, endX, endY, endZ, data);
            } else {
                EntityRaycaster.castEntity(world, startX, startY, startZ, endX, endY, endZ,
                        excluded, filter, data);
            }
        }

        if (data.hasBlock && (!data.hasEntity || data.blockDistance <= data.entityDistance)) {
            blockConsumer.onHit(RayTraceResult.Type.BLOCK, data.blockX, data.blockY, data.blockZ,
                    data.blockState, data.blockSide, data.blockHitX, data.blockHitY, data.blockHitZ,
                    data.blockDistance);
            return true;
        }
        if (data.hasEntity) {
            entityConsumer.onHit(data.entity, data.entitySide, data.entityHitX, data.entityHitY,
                    data.entityHitZ, data.entityDistance, data.relativeX, data.relativeY, data.relativeZ);
            return true;
        }
        return false;
    }

    private static boolean isFinite(double startX, double startY, double startZ,
                                    double endX, double endY, double endZ) {
        return Double.isFinite(startX) && Double.isFinite(startY) && Double.isFinite(startZ) &&
                Double.isFinite(endX) && Double.isFinite(endY) && Double.isFinite(endZ);
    }

    /**
     * Records the first block collision and the nearest entity hit for one shot.
     */
    private static final class ShotHitData implements RayHitConsumer, EntityHitConsumer {

        private boolean hasBlock;
        private int blockX;
        private int blockY;
        private int blockZ;
        private IBlockState blockState;
        @Nullable private EnumFacing blockSide;
        private double blockHitX;
        private double blockHitY;
        private double blockHitZ;
        private double blockDistance;

        private boolean hasEntity;
        private Entity entity;
        @Nullable private EnumFacing entitySide;
        private double entityHitX;
        private double entityHitY;
        private double entityHitZ;
        private double entityDistance;
        private double relativeX;
        private double relativeY;
        private double relativeZ;

        @Override
        public boolean onHit(RayTraceResult.Type type, int blockX, int blockY, int blockZ, IBlockState state,
                             @Nullable EnumFacing side, double hitX, double hitY, double hitZ, double distance) {
            if (type == RayTraceResult.Type.BLOCK) {
                this.hasBlock = true;
                this.blockX = blockX;
                this.blockY = blockY;
                this.blockZ = blockZ;
                this.blockState = state;
                this.blockSide = side;
                this.blockHitX = hitX;
                this.blockHitY = hitY;
                this.blockHitZ = hitZ;
                this.blockDistance = distance;
            }
            return false;
        }

        @Override
        public void onHit(Entity entity, @Nullable EnumFacing side, double hitX, double hitY, double hitZ,
                          double distance, double relativeX, double relativeY, double relativeZ) {
            this.hasEntity = true;
            this.entity = entity;
            this.entitySide = side;
            this.entityHitX = hitX;
            this.entityHitY = hitY;
            this.entityHitZ = hitZ;
            this.entityDistance = distance;
            this.relativeX = relativeX;
            this.relativeY = relativeY;
            this.relativeZ = relativeZ;
        }
    }
}
