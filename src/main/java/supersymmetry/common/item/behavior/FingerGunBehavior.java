package supersymmetry.common.item.behavior;

import java.util.List;
import java.util.Locale;
import java.util.Objects;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

import org.jspecify.annotations.Nullable;

import gregtech.api.items.metaitem.stats.IItemBehaviour;
import supersymmetry.api.raycast.EntityRaycaster;
import supersymmetry.api.raycast.RaycastOptions;
import supersymmetry.api.raycast.VoxelRaycaster;
import supersymmetry.common.world.FixedStepExplosion;

/**
 * This is just for a debug item that casts a ray along the player's look vector and prints the
 * {@link VoxelRaycaster} block result and the {@link EntityRaycaster} entity result next to their
 * vanilla counterparts for comparison. Don't give this to items that are obtainable in survival.
 */
public class FingerGunBehavior implements IItemBehaviour {

    private static final double REACH = 100.0D;
    private static final double HIT_VEC_EPSILON = 1.0E-4D;
    private static final double SEARCH_EPSILON = 1.0E-7D;

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!world.isRemote) {
            Vec3d start = player.getPositionEyes(1.0F);
            Vec3d end = start.add(player.getLookVec().scale(REACH));

            RayTraceResult voxelResult = VoxelRaycaster.rayTraceBlocks(world, start, end, RaycastOptions.DEFAULT);
            RayTraceResult vanillaResult = world.rayTraceBlocks(start, end, false, false, false);
            boolean matches = matches(voxelResult, vanillaResult);

            player.sendMessage(new TextComponentString(String.format(Locale.ROOT,
                    "§e[Finger Gun] §7from %s to %s", formatVec(start), formatVec(end))));
            player.sendMessage(new TextComponentString("§b[VoxelRaycaster] §f" +
                    describe(world, start, voxelResult)));
            player.sendMessage(new TextComponentString((matches ? "§a[Vanilla] §f" : "§c[Vanilla] §f") +
                    describe(world, start, vanillaResult) + (matches ? " §a(match)" : " §c(mismatch)")));

            EntityHitData entityHit = new EntityHitData();
            boolean hitEntity = EntityRaycaster.castEntity(world, start, end, player, null, entityHit::set);
            EntityHitData vanillaEntityHit = castVanillaEntity(world, start, end, player);
            if (hitEntity || vanillaEntityHit != null) {
                boolean entityMatches = matchesEntity(hitEntity ? entityHit : null, vanillaEntityHit);
                player.sendMessage(new TextComponentString("§d[EntityRaycaster] §f" +
                        (hitEntity ? describe(entityHit) : "none")));
                player.sendMessage(new TextComponentString(
                        (entityMatches ? "§a[VanillaEntity] §f" : "§c[VanillaEntity] §f") +
                                (vanillaEntityHit != null ? describe(vanillaEntityHit) : "none") +
                                (entityMatches ? " §a(match)" : " §c(mismatch)")));
            }

            if (player.isSneaking()) {
                Vec3d center = resolveExplosionCenter(start, end, voxelResult, hitEntity ? entityHit : null);
                FixedStepExplosion.detonate(world, null, center.x, center.y, center.z,
                        FixedStepExplosion.TNT_STRENGTH, explosionSeed(world, center));
            }
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    private static Vec3d resolveExplosionCenter(Vec3d start, Vec3d end, @Nullable RayTraceResult voxelResult,
                                                @Nullable EntityHitData entityHit) {
        Vec3d center = voxelResult != null ? voxelResult.hitVec : null;
        if (entityHit != null) {
            Vec3d entityPoint = new Vec3d(entityHit.hitX, entityHit.hitY, entityHit.hitZ);
            if (center == null || start.squareDistanceTo(entityPoint) < start.squareDistanceTo(center)) {
                center = entityPoint;
            }
        }
        return center != null ? center : end;
    }

    private static long explosionSeed(World world, Vec3d center) {
        long seed = world.getWorldInfo().getSeed();
        seed ^= world.getTotalWorldTime() * 0x9E3779B97F4A7C15L;
        seed = Long.rotateLeft(seed, 21) ^ Double.doubleToLongBits(center.x);
        seed = Long.rotateLeft(seed, 21) ^ Double.doubleToLongBits(center.y);
        seed = Long.rotateLeft(seed, 21) ^ Double.doubleToLongBits(center.z);
        return seed;
    }

    @Nullable private static EntityHitData castVanillaEntity(World world, Vec3d start, Vec3d end, Entity excluded) {
        AxisAlignedBB searchBox = new AxisAlignedBB(
                Math.min(start.x, end.x) - SEARCH_EPSILON, Math.min(start.y, end.y) - SEARCH_EPSILON,
                Math.min(start.z, end.z) - SEARCH_EPSILON, Math.max(start.x, end.x) + SEARCH_EPSILON,
                Math.max(start.y, end.y) + SEARCH_EPSILON, Math.max(start.z, end.z) + SEARCH_EPSILON);
        List<Entity> candidates = world.getEntitiesInAABBexcluding(excluded, searchBox, null);
        EntityHitData best = null;
        double bestDistanceSq = Double.POSITIVE_INFINITY;
        for (Entity entity : candidates) {
            RayTraceResult result = entity.getEntityBoundingBox().calculateIntercept(start, end);
            if (result == null || result.hitVec == null) {
                continue;
            }
            double distanceSq = start.squareDistanceTo(result.hitVec);
            if (distanceSq < bestDistanceSq) {
                bestDistanceSq = distanceSq;
                EntityHitData data = new EntityHitData();
                data.setVanilla(entity, result.sideHit, result.hitVec, start);
                best = data;
            }
        }
        return best;
    }

    private static String describe(World world, Vec3d start, @Nullable RayTraceResult result) {
        if (result == null) {
            return "null";
        }
        BlockPos pos = result.getBlockPos();
        Vec3d hit = result.hitVec;
        String state = pos != null ? String.valueOf(world.getBlockState(pos)) : "?";
        String hitText = hit != null ? formatVec(hit) : "null";
        double distance = hit != null ? distance(start, hit) : -1.0D;
        return String.format(Locale.ROOT, "type=%s pos=%s side=%s hit=%s dist=%.4f state=%s",
                result.typeOfHit, pos, result.sideHit, hitText, distance, state);
    }

    private static String describe(EntityHitData hit) {
        String name = hit.entity.getClass().getSimpleName() + "[" + hit.entity.getName() + "]";
        return String.format(Locale.ROOT,
                "entity=%s side=%s hit=(%.4f, %.4f, %.4f) dist=%.4f rel=(%.4f, %.4f, %.4f)",
                name, hit.side, hit.hitX, hit.hitY, hit.hitZ, hit.distance,
                hit.relativeX, hit.relativeY, hit.relativeZ);
    }

    private static boolean matches(@Nullable RayTraceResult first, @Nullable RayTraceResult second) {
        if (first == null || second == null) {
            return first == second;
        }
        if (first.typeOfHit != second.typeOfHit || first.sideHit != second.sideHit ||
                !Objects.equals(first.getBlockPos(), second.getBlockPos())) {
            return false;
        }
        Vec3d firstHit = first.hitVec;
        Vec3d secondHit = second.hitVec;
        if (firstHit == null || secondHit == null) {
            return firstHit == secondHit;
        }
        return firstHit.distanceTo(secondHit) <= HIT_VEC_EPSILON;
    }

    private static boolean matchesEntity(@Nullable EntityHitData first, @Nullable EntityHitData second) {
        if (first == null || second == null) {
            return first == second;
        }
        if (first.entity != second.entity || first.side != second.side) {
            return false;
        }
        double dx = first.hitX - second.hitX;
        double dy = first.hitY - second.hitY;
        double dz = first.hitZ - second.hitZ;
        return dx * dx + dy * dy + dz * dz <= HIT_VEC_EPSILON * HIT_VEC_EPSILON;
    }

    private static String formatVec(Vec3d vec) {
        return String.format(Locale.ROOT, "(%.4f, %.4f, %.4f)", vec.x, vec.y, vec.z);
    }

    private static double distance(Vec3d first, Vec3d second) {
        double dx = second.x - first.x;
        double dy = second.y - first.y;
        double dz = second.z - first.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static double relativePosition(double coordinate, double min, double max) {
        double size = max - min;
        if (size <= 0.0D) {
            return 0.0D;
        }
        double value = (coordinate - min) / size;
        if (value < 0.0D) {
            return 0.0D;
        }
        if (value > 1.0D) {
            return 1.0D;
        }
        return value;
    }

    private static final class EntityHitData {

        private Entity entity;
        @Nullable private EnumFacing side;
        private double hitX;
        private double hitY;
        private double hitZ;
        private double distance;
        private double relativeX;
        private double relativeY;
        private double relativeZ;

        void set(Entity entity, @Nullable EnumFacing side, double hitX, double hitY, double hitZ,
                 double distance, double relativeX, double relativeY, double relativeZ) {
            this.entity = entity;
            this.side = side;
            this.hitX = hitX;
            this.hitY = hitY;
            this.hitZ = hitZ;
            this.distance = distance;
            this.relativeX = relativeX;
            this.relativeY = relativeY;
            this.relativeZ = relativeZ;
        }

        void setVanilla(Entity entity, @Nullable EnumFacing side, Vec3d hitVec, Vec3d start) {
            this.entity = entity;
            this.side = side;
            this.hitX = hitVec.x;
            this.hitY = hitVec.y;
            this.hitZ = hitVec.z;
            this.distance = distance(start, hitVec);
            AxisAlignedBB box = entity.getEntityBoundingBox();
            this.relativeX = relativePosition(hitX, box.minX, box.maxX);
            this.relativeY = relativePosition(hitY, box.minY, box.maxY);
            this.relativeZ = relativePosition(hitZ, box.minZ, box.maxZ);
        }
    }
}
