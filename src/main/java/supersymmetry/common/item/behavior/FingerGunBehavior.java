package supersymmetry.common.item.behavior;

import java.util.Locale;
import java.util.Objects;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.world.World;

import org.jspecify.annotations.Nullable;

import gregtech.api.items.metaitem.stats.IItemBehaviour;
import supersymmetry.api.raycast.RaycastOptions;
import supersymmetry.api.raycast.VoxelRaycaster;

/**
 * This is just for a debug item that casts a ray along the player's look vector and prints the
 * {@link VoxelRaycaster} result next to the vanilla result for comparison. Don't give this to items
 * that are obtainable in survival.
 */
public class FingerGunBehavior implements IItemBehaviour {

    private static final double REACH = 100.0D;
    private static final double HIT_VEC_EPSILON = 1.0E-4D;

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
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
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

    private static String formatVec(Vec3d vec) {
        return String.format(Locale.ROOT, "(%.4f, %.4f, %.4f)", vec.x, vec.y, vec.z);
    }

    private static double distance(Vec3d first, Vec3d second) {
        double dx = second.x - first.x;
        double dy = second.y - first.y;
        double dz = second.z - first.z;
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }
}
