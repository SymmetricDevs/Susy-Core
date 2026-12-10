package supersymmetry.api.warfare.simulation;

import lombok.Getter;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.storage.WorldSavedData;
import org.jspecify.annotations.NonNull;

/**
 * Global clock to be used as a reference by all simulations, increases by 1 per server tick.
 * Assuming 20 ticks per second and a server that is always online it will run out after
 * 14,623,560,433 years, 10 months, 20 days, 46 minutes and 56 seconds.
 * Probably not an issue since it's also immune to setting the world time with in-game commands.
 */
public class GlobalClock extends WorldSavedData {

    public static final GlobalClock INSTANCE = new GlobalClock("globalClock");

    @Getter
    private static long time = 0;

    private GlobalClock(String name) {
        super(name);
    }

    public void tick() {
        time++;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
       time = nbt.getLong("globalSimulationTime");
    }

    @Override
    @NonNull
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        compound.setLong("globalSimulationTime", time);
        return compound;
    }
}
