package supersymmetry.common;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.block.BlockTorch;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.management.PlayerList;
import net.minecraft.world.GameRules;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.storage.WorldInfo;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.PlayerEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.items.ItemStackHandler;

import org.jetbrains.annotations.NotNull;

import gregtech.api.GregTechAPI;
import gregtech.api.util.GTTeleporter;
import gregtech.api.util.TeleportHandler;
import gregtech.common.items.MetaItems;
import gregtechfoodoption.item.GTFOMetaItem;
import supersymmetry.SuSyValues;
import supersymmetry.Supersymmetry;
import supersymmetry.api.SusyLog;
import supersymmetry.api.items.CargoItemStackHandler;
import supersymmetry.api.rocketry.ICargoInventory;
import supersymmetry.api.space.Planetoid;
import supersymmetry.api.space.dimension.WorldProviderSpace;
import supersymmetry.api.warfare.simulation.GlobalClock;
import supersymmetry.common.entities.EntityAbstractRocket;
import supersymmetry.common.entities.EntityDropPod;
import supersymmetry.common.entities.EntityEarthLandingSystem;
import supersymmetry.common.entities.EntityLander;
import supersymmetry.common.event.DimensionBreathabilityHandler;
import supersymmetry.common.event.DimensionRidingSwapData;
import supersymmetry.common.event.GravityHandler;
import supersymmetry.common.event.MobHordeWorldData;
import supersymmetry.common.item.SuSyArmorItem;
import supersymmetry.common.network.SPacketFirstJoin;
import supersymmetry.common.rocketry.LanderSpawnEntry;
import supersymmetry.common.rocketry.LanderSpawnQueue;
import supersymmetry.common.rocketry.spacecraft.SpacecraftRegistry;
import supersymmetry.common.sound.SoundPropagation;
import supersymmetry.common.warfare.simulations.Simulations;
import supersymmetry.common.world.PlanetoidHandler;
import supersymmetry.common.world.WorldProviderPlanet;
import supersymmetry.common.world.atmosphere.AtmosphereWorldData;

@Mod.EventBusSubscriber(modid = Supersymmetry.MODID)
public class EventHandlers {

    public static final String FIRST_SPAWN = Supersymmetry.MODID + ".first_spawn";
    public static List<DimensionRidingSwapData> travellingPassengers = new ArrayList<>();

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        NBTTagCompound playerData = event.player.getEntityData();
        NBTTagCompound data = playerData.hasKey(EntityPlayer.PERSISTED_NBT_TAG) ?
                playerData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG) : new NBTTagCompound();

        if (!event.player.getEntityWorld().isRemote && !data.getBoolean(FIRST_SPAWN)) {

            data.setBoolean(FIRST_SPAWN, true);
            playerData.setTag(EntityPlayer.PERSISTED_NBT_TAG, data);
            if (event.player.isCreative())
                return;

            GregTechAPI.networkHandler.sendTo(new SPacketFirstJoin(), (EntityPlayerMP) event.player);

            EntityDropPod dropPod = new EntityDropPod(event.player.getEntityWorld(), event.player.posX,
                    event.player.posY + 256, event.player.posZ);

            GTTeleporter teleporter = new GTTeleporter((WorldServer) event.player.world, event.player.posX,
                    event.player.posY + 256, event.player.posZ);
            TeleportHandler.teleport(event.player, event.player.dimension, teleporter, event.player.posX,
                    event.player.posY + 256, event.player.posZ);

            event.player.getEntityWorld().spawnEntity(dropPod);
            event.player.startRiding(dropPod);

            event.player.addItemStackToInventory(GTFOMetaItem.EMERGENCY_RATIONS.getStackForm(32));
            event.player.addItemStackToInventory(MetaItems.PROSPECTOR_LV.getChargedStack(100000));
        }
    }

    @SubscribeEvent
    public static void onWorldLoad(WorldEvent.Load event) {
        World world = event.getWorld();
        GameRules gameRules = world.getGameRules();

        if (!gameRules.hasRule("doInvasions")) {
            gameRules.addGameRule("doInvasions", "true", GameRules.ValueType.BOOLEAN_VALUE);
        }

        if (!gameRules.hasRule("factionViolence")) {
            gameRules.addGameRule("factionViolence", "true", GameRules.ValueType.BOOLEAN_VALUE);
        }

        if (!gameRules.hasRule("factionTagger")) {
            gameRules.addGameRule("factionTagger", "false", GameRules.ValueType.BOOLEAN_VALUE);
        }

        if (!world.isRemote) {
            // The clock lives in the overworld's map storage and must exist before any simulation
            // loaded from that world is reconstructed
            if (world.provider.getDimension() == 0) {
                GlobalClock.load(world);
            }
            // Load existing simulation data, or create it the first time this world is loaded
            Simulations.get(world);
        }
    }

    @SubscribeEvent
    public static void onWorldUnload(WorldEvent.Unload event) {
        if (!event.getWorld().isRemote) {
            Simulations.unload(event.getWorld());
        }
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        // One global tick for the whole server, not one per dimension.
        GlobalClock.tick();
        Simulations.tick();
        SpacecraftRegistry.tickServer(FMLCommonHandler.instance().getMinecraftServerInstance());
        SoundPropagation.tickServer();
    }

    @SubscribeEvent
    public static void onTrySpawnPortal(BlockEvent.PortalSpawnEvent event) {
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onWorldTick(TickEvent.WorldTickEvent event) {
        World world = event.world;
        if (world.isRemote || !(world instanceof WorldServer server)) {
            return;
        }
        if (!travellingPassengers.isEmpty()) {
            handleEntityTransfer();
        }
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        // Tick atmosphere system for planet dimensions
        if (world.provider instanceof WorldProviderPlanet) {
            AtmosphereWorldData data = AtmosphereWorldData.get(world);
            if (data.getGraph().tick(world)) {
                data.markDirty();
            }
        }
        if (world.provider instanceof WorldProviderSpace) {
            WorldInfo info = world.getWorldInfo();
            info.setRaining(false);
            info.setThundering(false);
            info.setRainTime(1);
            info.setThunderTime(1);
        }
        // Process lander spawn queue for all dimensions
        processLanderSpawnQueue(server);
        // this can be done earlier, saves some tps
        if (!world.getGameRules().getBoolean("doInvasions")) {
            return;
        }

        // to be replaced with a proper setter/getter in grs, we will have invasions in
        // other later dims as well
        if (world.provider.getDimension() != 0) {
            return;
        }

        PlayerList list = server.getMinecraftServer().getPlayerList();
        MobHordeWorldData mobHordeWorldData = MobHordeWorldData.get(world);
        list.getPlayers().forEach(p -> {
            try {
                mobHordeWorldData.getPlayerData(p.getPersistentID()).update(p);
            } catch (NBTException e) {
                throw new RuntimeException(e);
            }
        });
        mobHordeWorldData.markDirty();
    }

    // Ticks to wait after moving the player into the destination dimension before
    // re-mounting them. transferPlayerToDimension triggers a client respawn that
    // tears
    // down and rebuilds the client world (and player entity) twice; mounting before
    // that
    // settles binds the passenger to a transient client player that is immediately
    // discarded, leaving the player frozen with a phantom "unmount" prompt.
    private static final int MOUNT_DELAY = 4;

    private static @NotNull void handleEntityTransfer() {
        List<DimensionRidingSwapData> toRemove = new ArrayList<>();
        for (DimensionRidingSwapData data : travellingPassengers) {
            Entity mount = data.mount;
            List<Entity> passengers = data.passengers;
            if (passengers.isEmpty() || passengers.get(0).getServer() == null) {
                continue;
            }
            long now = mount.world.getTotalWorldTime();
            List<Entity> passengersToRemove = new ArrayList<>();
            for (Entity passenger : passengers) {
                if (!data.transferred) {
                    // Phase 1: move the player into the mount's dimension once the mount has
                    // settled there (>2 ticks). Deliberately do NOT mount on this tick.
                    if (mount.dimension != passenger.dimension && now - data.time > 2) {
                        WorldServer newWorld = passenger.getServer().getWorld(mount.dimension);
                        passenger.dismountRidingEntity();
                        passenger.setLocationAndAngles(mount.getPosition().getX(), mount.getPosition().getY(),
                                mount.getPosition().getZ(), mount.rotationYaw, mount.rotationPitch);
                        passenger.getServer().getPlayerList().transferPlayerToDimension((EntityPlayerMP) passenger,
                                mount.dimension, new GTTeleporter(newWorld, mount.getPosition().getX(),
                                        mount.getPosition().getY(), mount.getPosition().getZ()));
                        Entity realMount = newWorld.getEntityFromUuid(mount.getPersistentID());
                        if (realMount != null) {
                            realMount.forceSpawn = true;
                        }
                        data.transferred = true;
                        data.transferTime = now;
                    }
                } else if (now - data.transferTime > MOUNT_DELAY) {
                    // Phase 2: the client has rebuilt its world around the now-stable player
                    // entity (which retains the original entity id). Mount, and re-send the
                    // passenger packet explicitly in case the client missed the tracker's
                    // update mid-reload. If the mount isn't registered in the destination
                    // world yet, keep retrying until the hard timeout below.
                    WorldServer newWorld = passenger.getServer().getWorld(mount.dimension);
                    Entity realMount = newWorld.getEntityFromUuid(mount.getPersistentID());
                    if (realMount != null) {
                        passenger.startRiding(realMount);
                        passengersToRemove.add(passenger);
                    }
                }
            }
            for (Entity passenger : passengersToRemove) {
                data.passengers.remove(passenger);
            }
            if (passengers.isEmpty() || now - data.time > 200) {
                toRemove.add(data);
            }
        }
        for (DimensionRidingSwapData data : toRemove) {
            travellingPassengers.remove(data);
        }
    }

    public static boolean isEntityTravelling(Entity entity) {
        return travellingPassengers.stream().anyMatch(data -> data.passengers.contains(entity));
    }

    @SubscribeEvent
    public static void onEntityTick(TickEvent.WorldTickEvent event) {
        if (!event.world.isRemote && event.world.getTotalWorldTime() % 20 == 0 &&
                event.phase == TickEvent.Phase.START) {
            for (Entity entity : event.world.getEntities(EntityLivingBase.class, (_) -> true)) {
                DimensionBreathabilityHandler.tickEntity(entity);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.NORMAL)
    public static void onEntityLivingFallEventStart(LivingFallEvent event) {
        Entity armor = event.getEntity();
        if (armor instanceof EntityPlayer player) {
            ItemStack boots = player.getItemStackFromSlot(EntityEquipmentSlot.FEET);
            if (!boots.isEmpty() && boots.getItem() instanceof SuSyArmorItem) {
                if (player.fallDistance > 3.2F) {
                    player.fallDistance = 0;
                }
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onEntityLivingFallEvent(LivingFallEvent event) {
        event.setDistance(
                (float) (event.getDistance() * GravityHandler.getGravityMultiplier(event.getEntity().world)));

        Entity armor = event.getEntity();
        if (armor instanceof EntityPlayer player) {
            ItemStack boots = player.getItemStackFromSlot(EntityEquipmentSlot.FEET);
            if (!boots.isEmpty() && boots.getItem() instanceof SuSyArmorItem) {
                player.fallDistance = event.getDistance();
            }
        }
    }

    @SubscribeEvent
    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        World world = event.getWorld();
        if (world.isRemote || !(world.provider instanceof WorldProviderPlanet)) return;

        AtmosphereWorldData data = AtmosphereWorldData.getIfPresent(world);
        if (data == null) return; // fake world (e.g. LittleTiles animation). fixes crash
                                  // https://discord.com/channels/881234100504109166/1350749915969490974/1554872016610402348

        if (data.getGraph().onBlockChanged(world, event.getPos())) {
            data.markDirty();
        }
    }

    @SubscribeEvent
    public static void onBlockPlaceEvent(BlockEvent.EntityPlaceEvent event) {
        if (event.getWorld().provider instanceof WorldProviderPlanet provider && !provider.getPlanet().supportsFire) {
            Block block = event.getPlacedBlock().getBlock();
            if (block instanceof BlockTorch) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onPickUpItem(EntityItemPickupEvent event) {
        if (event.getEntityPlayer() != null &&
                event.getEntityPlayer().getRidingEntity() instanceof EntityAbstractRocket) {
            event.setCanceled(true);
        }
    }

    /**
     * Processes the lander spawn queue, decrementing timers and spawning landers
     * when ready. This method handles cross-dimensional spawning and ensures chunks
     * are loaded.
     */
    private static void processLanderSpawnQueue(WorldServer world) {
        LanderSpawnQueue queue = LanderSpawnQueue.get(world);

        if (queue.isEmpty()) {
            return;
        }

        List<LanderSpawnEntry> toRemove = new ArrayList<>();

        for (LanderSpawnEntry entry : queue.getEntries()) {
            entry.decrementTicks();

            if (entry.isReadyToSpawn()) {
                spawnLander(world, entry);
                toRemove.add(entry);
            }
        }

        // Remove spawned entries from queue
        for (LanderSpawnEntry entry : toRemove) {
            queue.removeEntry(entry.getUuid());
        }

        if (!toRemove.isEmpty()) {
            queue.markDirty();
        }
    }

    /**
     * Spawns a lander entity based on the provided spawn entry. Handles
     * cross-dimensional spawning and inventory loading.
     */
    private static void spawnLander(WorldServer originWorld, LanderSpawnEntry entry) {
        try {
            // Get the target world (may be different dimension)
            WorldServer targetWorld = originWorld.getMinecraftServer().getWorld(entry.getDimensionId());

            if (targetWorld == null) {
                SusyLog.logger.error("Failed to spawn lander: dimension {} does not exist", entry.getDimensionId());
                return;
            }

            // Create the lander entity
            ICargoInventory lander;
            int dim = entry.getDimensionId();
            Planetoid p = Planetoid.fromDimension(dim);
            double g = PlanetoidHandler.get(dim) == null ? SuSyValues.G0 :
                    PlanetoidHandler.get(dim).gravity * SuSyValues.G0;
            if (p.getSurfacePressure() > 10000 && g > 0.4) {
                lander = new EntityEarthLandingSystem(targetWorld, entry.getX(), 350, entry.getZ());
            } else {
                lander = new EntityLander(targetWorld, entry.getX(), 350, entry.getZ());
            }

            CargoItemStackHandler cargo = new CargoItemStackHandler(36, Integer.MAX_VALUE);
            lander.setInventory(cargo);

            // Load inventory if present
            if (entry.getInventoryData() != null) {
                ItemStackHandler inventory = new ItemStackHandler(36);
                inventory.deserializeNBT(entry.getInventoryData());

                // Copy items to lander's inventory, which only ever exposes a single slot
                for (int i = 0; i < inventory.getSlots(); i++) {
                    cargo.insertItem(0, inventory.getStackInSlot(i), false);
                }
            }

            // Spawn the lander, even if nobody has the chunk loaded
            Entity landerEntity = (Entity) lander;
            landerEntity.forceSpawn = true;
            if (!targetWorld.spawnEntity(landerEntity)) {
                SusyLog.logger.error("Failed to spawn lander: {}", entry);
                return;
            }

            SusyLog.logger.info("Spawned lander at ({}, {}, {}) in dimension {}", entry.getX(), entry.getY(),
                    entry.getZ(), entry.getDimensionId());

        } catch (Exception e) {
            SusyLog.logger.error("Error spawning lander: {}", entry, e);
        }
    }
}
