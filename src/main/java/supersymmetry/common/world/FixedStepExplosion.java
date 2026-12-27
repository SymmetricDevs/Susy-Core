package supersymmetry.common.world;

import java.util.Arrays;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.enchantment.EnchantmentProtection;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.util.DamageSource;
import net.minecraft.util.EnumParticleTypes;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import net.minecraftforge.event.ForgeEventFactory;

import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import supersymmetry.api.raycast.distributions.CubeShellDistribution;
import supersymmetry.api.raycast.FixedStepCallback;
import supersymmetry.api.raycast.FixedStepOptions;
import supersymmetry.api.raycast.FixedStepRaycaster;
import supersymmetry.api.raycast.distributions.RayDistribution;
import supersymmetry.api.raycast.RayRandom;
import supersymmetry.api.raycast.RaySample;
import supersymmetry.api.raycast.RaycastWorkspace;

/**
 * Explosion implementation whose block scan is driven by {@link FixedStepRaycaster}.
 * <p>
 * The ray distribution, sample spacing, per-ray power roll, resistance cost, and destroyability
 * checks mirror vanilla {@code Explosion#doExplosionA()} as closely as practical while keeping the
 * block scan deterministic for a given seed. Unlike vanilla, item drops are never spawned and fire
 * is never placed. Entity damage, knockback, Forge explosion events, block explosion hooks, sound,
 * and particles follow the vanilla behavior.
 */
public final class FixedStepExplosion extends Explosion {

    /** Vanilla TNT explosion strength. */
    public static final float TNT_STRENGTH = 4.0F;

    /** Vanilla per-sample power decay applied after each fixed step. */
    private static final float SAMPLE_POWER_DECAY = 0.22500001F;
    /** Lower bound of the vanilla random ray-power multiplier. */
    private static final float MIN_RAY_POWER_FACTOR = 0.7F;
    /** Width of the vanilla random ray-power multiplier range. */
    private static final float RAY_POWER_FACTOR_RANGE = 0.6F;
    /** Vanilla resistance offset added before scaling the block cost. */
    private static final float RESISTANCE_OFFSET = 0.3F;
    /** Vanilla resistance cost scale. */
    private static final float RESISTANCE_SCALE = 0.3F;
    /** Minimum sample cap, leaving headroom for custom negative-resistance blocks. */
    private static final int MIN_SAMPLE_LIMIT = 64;
    /** Salt for the separate deterministic effect RNG stream. */
    private static final long EFFECT_SEED_SALT = 0x6A09E667F3BCC909L;

    /** World being modified. */
    private final World world;
    /** Exploder entity, if any. */
    @Nullable private final Entity exploder;
    /** Explosion center X coordinate. */
    private final double x;
    /** Explosion center Y coordinate. */
    private final double y;
    /** Explosion center Z coordinate. */
    private final double z;
    /** Explosion strength/radius. */
    private final float size;
    /** Whether terrain is destroyed by this explosion. */
    private final boolean damagesTerrain;
    /** Deterministic seed for block scan and effects. */
    private final long seed;
    /** Deterministic RNG used for effect-only decisions. */
    private final RayRandom effectRandom;

    /**
     * Creates a deterministic fixed-step explosion.
     *
     * @param world
     *                       world to explode in
     * @param exploder
     *                       entity credited as the exploder, or {@code null}
     * @param x
     *                       explosion center X coordinate
     * @param y
     *                       explosion center Y coordinate
     * @param z
     *                       explosion center Z coordinate
     * @param size
     *                       explosion strength/radius; TNT uses {@link #TNT_STRENGTH}
     * @param damagesTerrain
     *                       whether the explosion destroys terrain
     * @param seed
     *                       deterministic seed for ray power rolls and effects
     */
    public FixedStepExplosion(World world, @Nullable Entity exploder, double x, double y, double z,
                              float size, boolean damagesTerrain, long seed) {
        super(world, exploder, x, y, z, size, false, damagesTerrain);
        if (world == null) {
            throw new NullPointerException("world");
        }
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("explosion center must be finite");
        }
        if (!Float.isFinite(size) || size <= 0.0F) {
            throw new IllegalArgumentException("size must be finite and positive: " + size);
        }
        this.world = world;
        this.exploder = exploder;
        this.x = x;
        this.y = y;
        this.z = z;
        this.size = size;
        this.damagesTerrain = damagesTerrain;
        this.seed = seed;
        this.effectRandom = new RayRandom(seed ^ EFFECT_SEED_SALT);
    }

    /**
     * Creates and executes a fixed-step explosion, firing the same Forge start/detonate events as
     * {@link World#newExplosion}.
     *
     * @param world
     *                 world to explode in
     * @param exploder
     *                 entity credited as the exploder, or {@code null}
     * @param x
     *                 explosion center X coordinate
     * @param y
     *                 explosion center Y coordinate
     * @param z
     *                 explosion center Z coordinate
     * @param size
     *                 explosion strength/radius; TNT uses {@link #TNT_STRENGTH}
     * @param seed
     *                 deterministic seed for ray power rolls and effects
     * @return the explosion instance
     */
    public static Explosion detonate(World world, @Nullable Entity exploder, double x, double y, double z,
                                     float size, long seed) {
        FixedStepExplosion explosion = new FixedStepExplosion(world, exploder, x, y, z, size, true, seed);
        if (ForgeEventFactory.onExplosionStart(world, explosion)) {
            return explosion;
        }
        explosion.doExplosionA();
        explosion.doExplosionB(true);
        return explosion;
    }

    @Override
    public void doExplosionA() {
        LongOpenHashSet affectedCells = new LongOpenHashSet(256);
        RayDistribution distribution = new CubeShellDistribution();
        int rayCount = distribution.rayCount();
        RaySample sample = new RaySample();
        RayRandom rayRandom = new RayRandom();

        double maxRayPower = size * (MIN_RAY_POWER_FACTOR + RAY_POWER_FACTOR_RANGE);
        int maxSamples = Math.min(FixedStepOptions.MAX_SAMPLES_LIMIT,
                Math.max(MIN_SAMPLE_LIMIT, (int) Math.floor(maxRayPower / SAMPLE_POWER_DECAY) + 2));
        FixedStepOptions options = new FixedStepOptions(FixedStepOptions.DEFAULT_STEP_LENGTH,
                Double.POSITIVE_INFINITY, maxSamples, false);
        ExplosionCostCallback callback = new ExplosionCostCallback(this, world, exploder, affectedCells);

        try (RaycastWorkspace workspace = new RaycastWorkspace()) {
            for (int rayIndex = 0; rayIndex < rayCount; rayIndex++) {
                distribution.getRay(rayIndex, seed, sample);
                rayRandom.reseed(seed, rayIndex);
                float rayPower = size * (MIN_RAY_POWER_FACTOR +
                        rayRandom.nextFloat() * RAY_POWER_FACTOR_RANGE);
                FixedStepRaycaster.cast(world, x, y, z, sample.x(), sample.y(), sample.z(),
                        rayPower, options, true, workspace, rayIndex, callback);
            }
        }

        long[] keys = affectedCells.toLongArray();
        Arrays.sort(keys);
        List<BlockPos> affectedBlocks = getAffectedBlockPositions();
        affectedBlocks.clear();
        for (long key : keys) {
            affectedBlocks.add(BlockPos.fromLong(key));
        }

        float diameter = size * 2.0F;
        int minX = MathHelper.floor(x - (double) diameter - 1.0D);
        int maxX = MathHelper.floor(x + (double) diameter + 1.0D);
        int minY = MathHelper.floor(y - (double) diameter - 1.0D);
        int maxY = MathHelper.floor(y + (double) diameter + 1.0D);
        int minZ = MathHelper.floor(z - (double) diameter - 1.0D);
        int maxZ = MathHelper.floor(z + (double) diameter + 1.0D);
        List<Entity> entities = world.getEntitiesWithinAABBExcludingEntity(exploder,
                new AxisAlignedBB((double) minX, (double) minY, (double) minZ,
                        (double) maxX, (double) maxY, (double) maxZ));
        ForgeEventFactory.onExplosionDetonate(world, this, entities, diameter);
        Vec3d center = new Vec3d(x, y, z);

        for (Entity entity : entities) {
            if (entity.isImmuneToExplosions()) {
                continue;
            }
            double distanceRatio = entity.getDistance(x, y, z) / (double) diameter;
            if (distanceRatio > 1.0D) {
                continue;
            }
            double dx = entity.posX - x;
            double dy = entity.posY + (double) entity.getEyeHeight() - y;
            double dz = entity.posZ - z;
            double distance = (double) MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
            if (distance == 0.0D) {
                continue;
            }
            dx /= distance;
            dy /= distance;
            dz /= distance;
            double density = (double) world.getBlockDensity(center, entity.getEntityBoundingBox());
            double impact = (1.0D - distanceRatio) * density;
            entity.attackEntityFrom(DamageSource.causeExplosionDamage(this),
                    (float) ((int) ((impact * impact + impact) / 2.0D * 7.0D * (double) diameter + 1.0D)));
            double knockback = impact;
            if (entity instanceof EntityLivingBase) {
                knockback = EnchantmentProtection.getBlastDamageReduction((EntityLivingBase) entity, impact);
            }
            entity.motionX += dx * knockback;
            entity.motionY += dy * knockback;
            entity.motionZ += dz * knockback;
            if (entity instanceof EntityPlayer) {
                EntityPlayer player = (EntityPlayer) entity;
                if (!player.isSpectator() && (!player.isCreative() || !player.capabilities.isFlying)) {
                    getPlayerKnockbackMap().put(player, new Vec3d(dx * impact, dy * impact, dz * impact));
                }
            }
        }
    }

    @Override
    public void doExplosionB(boolean spawnParticles) {
        world.playSound((EntityPlayer) null, x, y, z, SoundEvents.ENTITY_GENERIC_EXPLODE,
                SoundCategory.BLOCKS, 4.0F,
                (1.0F + (effectRandom.nextFloat() - effectRandom.nextFloat()) * 0.2F) * 0.7F);

        if (size >= 2.0F && damagesTerrain) {
            world.spawnParticle(EnumParticleTypes.EXPLOSION_HUGE, x, y, z, 1.0D, 0.0D, 0.0D);
        } else {
            world.spawnParticle(EnumParticleTypes.EXPLOSION_LARGE, x, y, z, 1.0D, 0.0D, 0.0D);
        }

        if (!damagesTerrain) {
            return;
        }
        for (BlockPos pos : getAffectedBlockPositions()) {
            IBlockState state = world.getBlockState(pos);
            Block block = state.getBlock();
            if (spawnParticles) {
                double particleX = (double) ((float) pos.getX() + effectRandom.nextFloat());
                double particleY = (double) ((float) pos.getY() + effectRandom.nextFloat());
                double particleZ = (double) ((float) pos.getZ() + effectRandom.nextFloat());
                double dx = particleX - x;
                double dy = particleY - y;
                double dz = particleZ - z;
                double distance = (double) MathHelper.sqrt(dx * dx + dy * dy + dz * dz);
                if (distance != 0.0D) {
                    dx /= distance;
                    dy /= distance;
                    dz /= distance;
                    double speed = 0.5D / (distance / (double) size + 0.1D);
                    speed *= (double) (effectRandom.nextFloat() * effectRandom.nextFloat() + 0.3F);
                    dx *= speed;
                    dy *= speed;
                    dz *= speed;
                    world.spawnParticle(EnumParticleTypes.EXPLOSION_NORMAL,
                            (particleX + x) / 2.0D, (particleY + y) / 2.0D, (particleZ + z) / 2.0D,
                            dx, dy, dz);
                    world.spawnParticle(EnumParticleTypes.SMOKE_NORMAL,
                            particleX, particleY, particleZ, dx, dy, dz);
                }
            }
            if (state.getMaterial() != Material.AIR) {
                block.onBlockExploded(world, pos, this);
            }
        }
    }

    /**
     * Packs block coordinates using the same layout as {@link BlockPos#toLong()}.
     *
     * @param cellX
     *              cell X coordinate
     * @param cellY
     *              cell Y coordinate
     * @param cellZ
     *              cell Z coordinate
     * @return packed coordinate key
     */
    private static long packCell(int cellX, int cellY, int cellZ) {
        return ((long) cellX & 0x3FFFFFFL) << 38 |
                ((long) cellY & 0xFFFL) << 26 |
                ((long) cellZ & 0x3FFFFFFL);
    }

    /**
     * Vanilla-style block cost callback adapted to the grouped fixed-step kernel.
     * <p>
     * The kernel only invokes callbacks for non-air cells, while vanilla applies the per-sample
     * base decay in air as well. This callback tracks the last processed sample and subtracts the
     * decay for any skipped air samples using the sample indices supplied by the kernel.
     */
    private static final class ExplosionCostCallback implements FixedStepCallback {

        /** Owning explosion context passed to block hooks. */
        private final Explosion explosion;
        /** World used for block hooks. */
        private final World world;
        /** Exploder entity, if any. */
        @Nullable private final Entity exploder;
        /** Collected affected cell keys. */
        private final LongOpenHashSet affectedCells;
        /** Current ray index, used to reset per-ray state. */
        private int currentRayIndex = Integer.MIN_VALUE;
        /** Last fixed-step sample index processed for the current ray. */
        private int lastProcessedSample = -1;
        /** Remaining ray power, kept in float precision to match vanilla arithmetic. */
        private float power;

        ExplosionCostCallback(Explosion explosion, World world, @Nullable Entity exploder,
                              LongOpenHashSet affectedCells) {
            this.explosion = explosion;
            this.world = world;
            this.exploder = exploder;
            this.affectedCells = affectedCells;
        }

        @Override
        public double onCell(World callbackWorld, int cellX, int cellY, int cellZ, IBlockState state,
                             int sampleCount, double incomingPower, double stepLength,
                             int firstSampleIndex, int rayIndex) {
            if (rayIndex != currentRayIndex) {
                currentRayIndex = rayIndex;
                power = (float) incomingPower;
                lastProcessedSample = -1;
            }

            int skippedSamples = lastProcessedSample < 0 ?
                    firstSampleIndex : firstSampleIndex - lastProcessedSample - 1;
            for (int skipped = 0; skipped < skippedSamples; skipped++) {
                power -= SAMPLE_POWER_DECAY;
                if (!(power > 0.0F)) {
                    return power;
                }
            }

            BlockPos pos = new BlockPos(cellX, cellY, cellZ);
            float resistance = exploder != null ?
                    exploder.getExplosionResistance(explosion, world, pos, state) :
                    state.getBlock().getExplosionResistance(world, pos, (Entity) null, explosion);
            float sampleCost = (resistance + RESISTANCE_OFFSET) * RESISTANCE_SCALE;
            long packedCell = packCell(cellX, cellY, cellZ);

            for (int sample = 0; sample < sampleCount; sample++) {
                if (!(power > 0.0F)) {
                    break;
                }
                power -= sampleCost;
                if (power > 0.0F && (exploder == null ||
                        exploder.canExplosionDestroyBlock(explosion, world, pos, state, power))) {
                    affectedCells.add(packedCell);
                }
                power -= SAMPLE_POWER_DECAY;
                lastProcessedSample = firstSampleIndex + sample;
                if (!(power > 0.0F)) {
                    break;
                }
            }
            return power;
        }
    }
}
