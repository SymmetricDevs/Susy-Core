package supersymmetry.common.warfare.simulations;

import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;

import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import supersymmetry.api.SusyLog;
import supersymmetry.api.warfare.simulation.GlobalClock;
import supersymmetry.api.warfare.simulation.PlanetSimulation;
import supersymmetry.api.warfare.simulation.SimulationTypes;

/**
 * Server-side owner of the loaded {@link PlanetSimulation} instances.
 * <p>
 * Simulations are loaded once when the server starts and then ticked from memory. They are only
 * written to disk through the vanilla {@link MapStorage} save cycle when their dirty flag is set.
 * Only this manager and the simulations themselves own simulation state; clients never receive
 * simulation NBT.
 */
public final class Simulations {

    private static final Long2ObjectOpenHashMap<PlanetSimulation> loadedSimulations = new Long2ObjectOpenHashMap<>();
    private static final Map<Integer, Class<? extends PlanetSimulation>> simulationTypes = new HashMap<>();

    static {
        // Register object/event types before any simulation is loaded from map storage.
        SimulationTypes.init();
    }

    private Simulations() {}

    /**
     * Registers a specialised simulation type for a dimension. The class must have a public
     * {@code (String name)} constructor, as required by {@link MapStorage#getOrLoadData}.
     * <p>
     * Dimensions without a registration use {@link DefaultPlanetSimulation}.
     *
     * @param dimension
     *                  the dimension the simulation belongs to
     * @param type
     *                  the simulation class
     */
    public static void register(int dimension, Class<? extends PlanetSimulation> type) {
        simulationTypes.put(dimension, type);
    }

    /**
     * Returns the simulation for a server world, loading it from disk on first access.
     */
    public static @Nullable PlanetSimulation get(World world) {
        if (world == null || world.isRemote) {
            return null;
        }

        int dimension = world.provider.getDimension();
        PlanetSimulation simulation = loadedSimulations.get(dimension);
        if (simulation != null) {
            // Re-attach defensively: the map storage may hand back a cached instance across a
            // world reload while the manager still holds it.
            simulation.setWorld(world);
            return simulation;
        }

        MapStorage storage = world.getMapStorage();
        if (storage == null) {
            SusyLog.logger.error("Cannot load simulation for dimension {}: world has no map storage", dimension);
            return null;
        }

        String dataName = PlanetSimulation.getDataName(dimension);
        Class<? extends PlanetSimulation> type = simulationTypes.getOrDefault(dimension,
                DefaultPlanetSimulation.class);

        PlanetSimulation loaded = (PlanetSimulation) storage.getOrLoadData(type, dataName);
        if (loaded == null) {
            loaded = createSimulation(type, dataName);
            storage.setData(dataName, loaded);
        }

        // The world is not serialised with the data, so it must be re-attached every time the
        // simulation is (re)loaded from map storage.
        loaded.setWorld(world);
        loadedSimulations.put(dimension, loaded);
        return loaded;
    }

    /**
     * Returns a snapshot of all currently loaded simulations.
     */
    public static Collection<PlanetSimulation> getLoadedSimulations() {
        return Collections.unmodifiableCollection(new ArrayList<>(loadedSimulations.values()));
    }

    /**
     * Ticks every loaded simulation. Only in-memory work happens here; dirty flags trigger actual
     * disk writes later during the vanilla save cycle.
     */
    public static void tick() {
        for (PlanetSimulation simulation : loadedSimulations.values()) {
            simulation.tick();
        }
    }

    /**
     * Marks every loaded simulation and the global clock dirty. Called when the server is stopping
     * so the shutdown save includes the final state.
     */
    public static void saveAll() {
        for (PlanetSimulation simulation : loadedSimulations.values()) {
            simulation.markDirty();
        }
        GlobalClock.markDirtyForSave();
    }

    /**
     * Drops the manager's reference to a world's simulation. The data itself remains owned by the
     * world's {@link MapStorage} and is reloaded on next access.
     */
    public static void unload(World world) {
        if (world != null) {
            PlanetSimulation simulation = loadedSimulations.remove(world.provider.getDimension());
            if (simulation != null) {
                simulation.clearTransientState();
            }
        }
    }

    /**
     * Clears all loaded references when the server has stopped.
     */
    public static void reset() {
        for (PlanetSimulation simulation : loadedSimulations.values()) {
            simulation.clearTransientState();
        }
        loadedSimulations.clear();
    }

    private static PlanetSimulation createSimulation(Class<? extends PlanetSimulation> type, String dataName) {
        try {
            return type.getConstructor(String.class).newInstance(dataName);
        } catch (NoSuchMethodException | InstantiationException | IllegalAccessException |
                 InvocationTargetException e) {
            throw new IllegalStateException("Cannot create simulation " + type.getName() +
                    "; it needs a public (String name) constructor", e);
        }
    }
}
