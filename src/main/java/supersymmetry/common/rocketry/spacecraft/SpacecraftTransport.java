package supersymmetry.common.rocketry.spacecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.FMLCommonHandler;

import org.jetbrains.annotations.Nullable;

import supersymmetry.SuSyValues;
import supersymmetry.api.items.CargoItemStackHandler;
import supersymmetry.api.rocketry.ICargoInventory;
import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.api.space.Orbit;
import supersymmetry.api.space.Planetoid;
import supersymmetry.api.space.dimension.WorldProviderSpace;
import supersymmetry.common.EventHandlers;
import supersymmetry.common.entities.EntityAbstractRocket;
import supersymmetry.common.entities.EntityEarthLandingSystem;
import supersymmetry.common.entities.EntityLander;
import supersymmetry.common.entities.EntitySpacecraft;
import supersymmetry.common.event.DimensionRidingSwapData;
import supersymmetry.common.rocketry.RocketConfiguration;
import supersymmetry.common.world.PlanetoidHandler;

/**
 * Moves crew and cargo between rockets, spacecraft and landers.
 */
public final class SpacecraftTransport {

    private static final String SPACECRAFT_KEY = "spacecraft";
    private static final String INSTRUMENT_KEY = "spacecraftInstrument";
    private static final int LANDING_HEIGHT = 350;
    private static final int LANDER_SEATS = 4;
    private static final int ORBIT_HEIGHT = 128;

    /** The entity that stands for each spacecraft, if there is any reason for it to exist. */
    private static final Map<Spacecraft, EntitySpacecraft> VIEWS = new WeakHashMap<>();

    private SpacecraftTransport() {}

    private static MinecraftServer getServer() {
        return FMLCommonHandler.instance().getMinecraftServerInstance();
    }

    /**
     * Replaces a rocket that has reached space with its spacecraft, and moves everything over. The rocket itself still
     * has to be removed.
     */
    public static void launch(EntityAbstractRocket rocket) {
        NBTTagCompound data = rocket.getEntityData();
        AbstractRocketBlueprint blueprint = AbstractRocketBlueprint.fromTag(data.getCompoundTag("rocket"));
        Planetoid body = Planetoid.fromDimension(rocket.dimension);
        Integer orbitDimension = WorldProviderSpace.getOrbitDimension(rocket.dimension);
        if (blueprint == null || body == null || orbitDimension == null) {
            return;
        }
        RocketConfiguration configuration = rocket.getRocketConfiguration();
        Orbit orbit = WorldProviderSpace.get(orbitDimension).orbit
                .withMeanAnomaly(rocket.world.rand.nextDouble() * 2 * Math.PI);
        Spacecraft spacecraft = Spacecraft.fromBlueprint(blueprint, blueprint.getName(), configuration.getOwnership(),
                body, orbit);
        spacecraft.setProgram(configuration.getProgram());
        if (rocket.getInventory() != null) {
            spacecraft.getCargo().deserializeNBT(rocket.getInventory().serializeNBT());
        }
        SpacecraftRegistry.get(getServer()).add(spacecraft);

        for (Entity passenger : new ArrayList<>(rocket.getPassengers())) {
            if (passenger instanceof EntityPlayerMP player) {
                board(spacecraft, player);
            }
        }
    }

    private static void board(Spacecraft spacecraft, EntityPlayerMP player) {
        spacecraft.addCrew(player.getUniqueID());
        EntitySpacecraft view = getView(spacecraft);
        if (view != null) {
            ride(player, view);
        }
    }

    private static void ride(EntityPlayerMP player, Entity mount) {
        if (player.dimension == mount.dimension) {
            // The client has to know the entity before it can ride it
            player.connection.setPlayerLocation(mount.posX, mount.posY, mount.posZ, player.rotationYaw,
                    player.rotationPitch);
            player.startRiding(mount, true);
        } else {
            List<Entity> passengers = new ArrayList<>();
            passengers.add(player);
            EventHandlers.travellingPassengers.add(new DimensionRidingSwapData(mount, passengers));
        }
    }

    /**
     * Keeps the crew where the spacecraft is, such as after it has travelled or when they log in.
     */
    static void updateCrew(MinecraftServer server, Spacecraft spacecraft) {
        for (UUID id : new ArrayList<>(spacecraft.getCrew())) {
            EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(id);
            if (player == null || !player.isEntityAlive() || EventHandlers.isEntityTravelling(player)) {
                continue;
            }
            if (!(player.world.provider instanceof WorldProviderSpace)) {
                // Must have died, or been teleported
                spacecraft.removeCrew(id);
                continue;
            }
            EntitySpacecraft view = getView(spacecraft);
            if (view != null && player.getRidingEntity() != view) {
                ride(player, view);
            }
        }
    }

    /**
     * @return the entity that stands for a spacecraft, which is created if necessary. Null if there is no orbit.
     */
    private static @Nullable EntitySpacecraft getView(Spacecraft spacecraft) {
        Planetoid body = spacecraft.getBody();
        Integer orbitDimension = body == null ? null : WorldProviderSpace.getOrbitDimension(body.getDimension());
        if (orbitDimension == null) {
            return null;
        }
        WorldServer world = getServer().getWorld(orbitDimension);
        EntitySpacecraft view = VIEWS.get(spacecraft);
        if (isLoaded(view) && view.world == world) {
            return view;
        }
        BlockPos position = getViewPosition(spacecraft);
        // It might have been saved with its chunk
        world.getChunk(position);
        for (EntitySpacecraft saved : world.getEntitiesWithinAABB(EntitySpacecraft.class,
                new AxisAlignedBB(position).grow(8))) {
            if (!saved.isDead && spacecraft.getId().equals(saved.getSpacecraftId())) {
                VIEWS.put(spacecraft, saved);
                return saved;
            }
        }
        view = new EntitySpacecraft(world, spacecraft.getId());
        view.setPosition(position.getX() + 0.5, position.getY(), position.getZ() + 0.5);
        view.forceSpawn = true;
        if (!world.spawnEntity(view)) {
            return null;
        }
        VIEWS.put(spacecraft, view);
        return view;
    }

    private static boolean isLoaded(@Nullable EntitySpacecraft view) {
        return view != null && !view.isDead &&
                ((WorldServer) view.world).getEntityFromUuid(view.getUniqueID()) == view;
    }

    // TODO: keep clear of space stations
    private static BlockPos getViewPosition(Spacecraft spacecraft) {
        int hash = spacecraft.getId().hashCode();
        return new BlockPos((hash & 0xFF) * 64, ORBIT_HEIGHT, (hash >> 8 & 0xFF) * 64);
    }

    /**
     * @return whether this entity should stand for the spacecraft, and not another one
     */
    public static boolean claimView(Spacecraft spacecraft, EntitySpacecraft view) {
        EntitySpacecraft current = VIEWS.get(spacecraft);
        if (current != view && isLoaded(current)) {
            return false;
        }
        VIEWS.put(spacecraft, view);
        return true;
    }

    /**
     * Sends a lander down to the surface.
     *
     * @return whether the crew went with it, and can come back
     */
    static boolean descend(Spacecraft spacecraft, LanderInstrument instrument, int x, int z, CargoFilter filter) {
        Planetoid body = spacecraft.getBody();
        if (body == null) {
            throw new SpacecraftException("no_orbit");
        }
        if (instrument.needsAtmosphere() && !hasThickAtmosphere(body)) {
            throw new SpacecraftException("no_atmosphere");
        }
        MinecraftServer server = getServer();
        List<EntityPlayerMP> crew = new ArrayList<>();
        if (instrument.canCarryCrew()) {
            for (UUID id : spacecraft.getCrew()) {
                EntityPlayerMP player = server.getPlayerList().getPlayerByUUID(id);
                if (player != null && player.isEntityAlive() && crew.size() < LANDER_SEATS) {
                    crew.add(player);
                }
            }
            if (crew.stream().anyMatch(EventHandlers::isEntityTravelling)) {
                throw new SpacecraftException("crew_boarding");
            }
        }

        EntityAbstractRocket lander = createLander(server.getWorld(body.getDimension()), body, x + 0.5, z + 0.5);
        CargoItemStackHandler hold = new CargoItemStackHandler(spacecraft.getCargo().getMaxVolume(), Integer.MAX_VALUE);
        ((ICargoInventory) lander).setInventory(hold);
        boolean canReturn = lander instanceof EntityLander && instrument.canCarryCrew();
        if (canReturn) {
            lander.getEntityData().setUniqueId(SPACECRAFT_KEY, spacecraft.getId());
            lander.getEntityData().setInteger(INSTRUMENT_KEY, spacecraft.getInstruments().indexOf(instrument));
        }
        // Nobody might have the chunk loaded
        lander.forceSpawn = true;
        if (!lander.world.spawnEntity(lander)) {
            throw new SpacecraftException("landing_failed");
        }
        spacecraft.getCargo().moveTo(hold, filter);
        for (EntityPlayerMP player : crew) {
            spacecraft.removeCrew(player.getUniqueID());
            ride(player, lander);
        }
        return canReturn && !crew.isEmpty();
    }

    /**
     * @return the kind of lander that suits a body, which has not been spawned yet
     */
    public static EntityAbstractRocket createLander(World surface, Planetoid body, double x, double z) {
        return hasThickAtmosphere(body) ? new EntityEarthLandingSystem(surface, x, LANDING_HEIGHT, z) :
                new EntityLander(surface, x, LANDING_HEIGHT, z);
    }

    private static boolean hasThickAtmosphere(Planetoid body) {
        PlanetoidHandler handler = PlanetoidHandler.get(body.getDimension());
        double gravity = handler == null ? SuSyValues.G0 : handler.gravity * SuSyValues.G0;
        return body.getSurfacePressure() > 10000 && gravity > 0.4;
    }

    /**
     * @return the spacecraft that a lander can return to right now, or null if there is none
     */
    public static @Nullable Spacecraft getMothership(EntityLander lander) {
        if (!lander.getEntityData().hasUniqueId(SPACECRAFT_KEY)) {
            return null;
        }
        Spacecraft spacecraft = SpacecraftRegistry.get(getServer())
                .getSpacecraft(lander.getEntityData().getUniqueId(SPACECRAFT_KEY));
        return spacecraft != null && spacecraft.getBody() == Planetoid.fromDimension(lander.dimension) ? spacecraft :
                null;
    }

    /**
     * Brings the crew and cargo of a lander back to its spacecraft. The lander itself still has to be removed.
     */
    public static void ascend(EntityLander lander) {
        Spacecraft spacecraft = getMothership(lander);
        if (spacecraft == null) {
            return;
        }
        lander.getInventory().moveTo(spacecraft.getCargo(), CargoFilter.EVERYTHING);
        for (Entity passenger : new ArrayList<>(lander.getPassengers())) {
            if (passenger instanceof EntityPlayerMP player) {
                board(spacecraft, player);
            }
        }
        if (spacecraft.getInstrument(lander.getEntityData()
                .getInteger(INSTRUMENT_KEY)) instanceof LanderInstrument instrument) {
            instrument.onReturn();
        }
    }
}
