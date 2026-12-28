package supersymmetry.common.warfare.ownership;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import org.jspecify.annotations.Nullable;

import gregtech.api.block.machines.BlockMachine;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import supersymmetry.Supersymmetry;
import supersymmetry.api.warfare.ownership.IOwnedMachine;
import supersymmetry.api.warfare.ownership.Ownership;

/**
 * Captures ownership on owned block machines when they are placed by a player.
 * <p>
 * Forge posts the block placement event after {@code BlockMachine.onBlockPlacedBy} in the normal
 * placement path, so the machine already exists. If a placement path creates the machine later,
 * the ownership snapshot is applied on a later server tick.
 */
@Mod.EventBusSubscriber(modid = Supersymmetry.MODID)
public final class OwnershipPlacementHandler {

    private static final Map<World, Map<BlockPos, Ownership>> PENDING_CAPTURES = new IdentityHashMap<>();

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
        Ownership ownership = OwnershipCapture.captureForPlacement(placer, world, pos);

        IOwnedMachine ownedMachine = findOwnedMachine(world, pos);
        if (ownedMachine != null) {
            applyIfUnowned(ownedMachine, ownership);
            return;
        }
        if (event.getPlacedBlock().getBlock() instanceof BlockMachine) {
            PENDING_CAPTURES.computeIfAbsent(world, key -> new HashMap<>())
                    .put(pos.toImmutable(), ownership);
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || PENDING_CAPTURES.isEmpty()) {
            return;
        }
        Map<World, Map<BlockPos, Ownership>> pending = new HashMap<>(PENDING_CAPTURES);
        PENDING_CAPTURES.clear();
        for (Map.Entry<World, Map<BlockPos, Ownership>> worldEntry : pending.entrySet()) {
            World world = worldEntry.getKey();
            if (world == null || world.isRemote) {
                continue;
            }
            for (Map.Entry<BlockPos, Ownership> entry : worldEntry.getValue().entrySet()) {
                IOwnedMachine ownedMachine = findOwnedMachine(world, entry.getKey());
                if (ownedMachine != null) {
                    applyIfUnowned(ownedMachine, entry.getValue());
                }
            }
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        PENDING_CAPTURES.remove(event.getWorld());
    }

    private static void applyIfUnowned(IOwnedMachine ownedMachine, Ownership ownership) {
        if (!ownedMachine.getOwnership().isPresent()) {
            ownedMachine.setOwnership(ownership);
        }
    }

    @Nullable private static IOwnedMachine findOwnedMachine(World world, BlockPos pos) {
        if (!(world.getTileEntity(pos) instanceof IGregTechTileEntity holder)) {
            return null;
        }
        MetaTileEntity metaTileEntity = holder.getMetaTileEntity();
        return metaTileEntity instanceof IOwnedMachine ? (IOwnedMachine) metaTileEntity : null;
    }
}
