package supersymmetry.common.warfare.simulations;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import org.jspecify.annotations.Nullable;

import supersymmetry.Supersymmetry;
import supersymmetry.api.SusyLog;
import supersymmetry.api.warfare.simulation.GlobalClock;
import supersymmetry.api.warfare.simulation.PlanetSimulation;
import supersymmetry.api.warfare.simulation.SimulatedObject;
import supersymmetry.api.warfare.simulation.SimulationEvent;

/**
 * Harmless diagnostic event used by admin commands to verify event dispatch, scheduling and
 * stale-event handling without changing world or simulation state.
 */
public class DebugSimulationEvent extends SimulationEvent {

    public static final String TYPE = Supersymmetry.MODID + ":debug_event";

    public DebugSimulationEvent(long timestamp, long objectID) {
        super(timestamp, objectID);
    }

    public DebugSimulationEvent(NBTTagCompound nbt) {
        super(nbt);
    }

    @Override
    public String getType() {
        return TYPE;
    }

    @Override
    public void dispatch(PlanetSimulation simulation, @Nullable World world) {
        SimulatedObject target = simulation.getObject(getObjectID());
        if (target == null) {
            SusyLog.logger.info("Discarding debug simulation event for missing object {}", getObjectID());
            return;
        }
        if (!target.isActive()) {
            SusyLog.logger.info("Discarding debug simulation event for inactive object #{}", getObjectID());
            return;
        }
        SusyLog.logger.info("Debug simulation event dispatched for object #{} [{}] at tick {}",
                target.getID(), target.getType(), GlobalClock.getTime());
    }
}
