package supersymmetry.common.warfare.ownership;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import supersymmetry.Supersymmetry;
import supersymmetry.api.warfare.ownership.IOwnedMachine;

/**
 * Captures ownership on owned block machines when they are placed by a player.
 * <p>
 * Forge posts the block placement event after {@code BlockMachine.onBlockPlacedBy}, which creates
 * the meta tile entity, so the machine is already available when this handler runs.
 */
@Mod.EventBusSubscriber(modid = Supersymmetry.MODID)
public final class OwnershipPlacementHandler {

    private OwnershipPlacementHandler() {}

    @SubscribeEvent
    public static void onBlockPlaced(BlockEvent.EntityPlaceEvent event) {
        World world = event.getWorld();
        if (world.isRemote) {
            return;
        }
        Entity entity = event.getEntity();
        if (!(entity instanceof EntityPlayer placer)) {
            return;
        }

        BlockPos pos = event.getPos();
        MetaTileEntity metaTileEntity = getMetaTileEntity(world, pos);
        if (!(metaTileEntity instanceof IOwnedMachine ownedMachine) ||
                ownedMachine.getOwnership().isPresent()) {
            return;
        }
        ownedMachine.setOwnership(OwnershipCapture.captureForPlacement(placer, world, pos));
    }

    private static MetaTileEntity getMetaTileEntity(World world, BlockPos pos) {
        if (world.getTileEntity(pos) instanceof IGregTechTileEntity holder) {
            return holder.getMetaTileEntity();
        }
        return null;
    }
}
