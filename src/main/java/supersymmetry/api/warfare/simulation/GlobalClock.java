package supersymmetry.api.warfare.simulation;

import lombok.Getter;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import supersymmetry.Supersymmetry;

/**
 * Global clock to be used as a reference by all simulations, increases by 1 per server tick.
 * Assuming 20 ticks per second and a server that is always online it will run out after
 * 14,623,560,433 years, 10 months, 20 days, 46 minutes and 56 seconds.
 * Probably not an issue since it's also immune to setting the world time with in-game commands.
 * <p>
 * The clock is stored once in the overworld's {@link MapStorage}, not once per dimension, and is
 * loaded when the server starts. It is only marked dirty every {@link #SAVE_INTERVAL_TICKS} ticks
 * (and when the server stops), so it does not cause a disk write on every tick.
 */
public class GlobalClock extends WorldSavedData {

    private static final String DATA_NAME = Supersymmetry.MODID + "_globalClock";
    private static final int SAVE_INTERVAL_TICKS = 200;

    @Getter
    private static long time = 0;
    private static int ticksSinceSave = 0;
    private static @Nullable GlobalClock active;

    public GlobalClock() {
        this(DATA_NAME);
    }

    public GlobalClock(String name) {
        super(name);
    }

    /**
     * Loads the global clock from the overworld's map storage. Must be called once when the server
     * starts, before any simulation ticks.
     *
     * @param world
     *            the overworld
     */
    public static void load(@Nullable World world) {
        if (world == null || world.isRemote || world.provider.getDimension() != 0) {
            return;
        }
        MapStorage storage = world.getMapStorage();
        if (storage == null) {
            return;
        }

        GlobalClock loaded = (GlobalClock) storage.getOrLoadData(GlobalClock.class, DATA_NAME);
        if (loaded == null) {
            loaded = new GlobalClock();
            storage.setData(DATA_NAME, loaded);
        }
        active = loaded;
        ticksSinceSave = 0;
    }

    /**
     * Advances the clock by one server tick. Called exactly once per server tick, not once per
     * dimension.
     */
    public static void tick() {
        time++;
        if (active != null && ++ticksSinceSave >= SAVE_INTERVAL_TICKS) {
            active.markDirty();
            ticksSinceSave = 0;
        }
    }

    /**
     * Marks the clock dirty immediately. Used when the server stops so the final value is included
     * in the shutdown save.
     */
    public static void markDirtyForSave() {
        if (active != null) {
            active.markDirty();
            ticksSinceSave = 0;
        }
    }

    /**
     * Clears the static state when the server has stopped, so the next server (or the next world in
     * singleplayer) starts from a clean clock.
     */
    public static void reset() {
        active = null;
        time = 0;
        ticksSinceSave = 0;
    }

    @Override
    public void readFromNBT(@NonNull NBTTagCompound nbt) {
        time = nbt.getLong("globalSimulationTime");
    }

    @NonNull
    @Override
    public NBTTagCompound writeToNBT(@NonNull NBTTagCompound compound) {
        compound.setLong("globalSimulationTime", time);
        return compound;
    }
}
