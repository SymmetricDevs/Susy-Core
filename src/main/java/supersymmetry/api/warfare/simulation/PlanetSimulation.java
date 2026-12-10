package supersymmetry.api.warfare.simulation;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectHeapPriorityQueue;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.storage.WorldSavedData;
import supersymmetry.Supersymmetry;
import supersymmetry.api.warfare.machines.ISensor;

/**
 *  Abstract base for all planet simulations
 */
public abstract class PlanetSimulation extends WorldSavedData {

    private static final String DATA_NAME = Supersymmetry.MODID + "_SimulationData";
    /**
     * Used to have a quick and easy way to determine the next event to trigger.
     * Inserting elements and removing the highest priority elements are O(log N)
     */
    private final ObjectHeapPriorityQueue<SimulationEvent> eventQueue = new ObjectHeapPriorityQueue<>();
    /**
     * Used for fast lookup by ID. Lookup by ID is O(1)
     */
    private final Long2ObjectOpenHashMap<SimulatedObject> objects = new Long2ObjectOpenHashMap<>();
    private final ObjectOpenHashSet<ISensor> sensors = new ObjectOpenHashSet<>();

    private SimulatedObject currentObject;

    public PlanetSimulation(int dimension) {
        this(DATA_NAME + dimension);
    }

    public PlanetSimulation(String name) {
        super(name);
    }

    public void addObject(SimulatedObject object) {
        objects.put(object.getID(), object);
    }

    public void addEvent(SimulationEvent event) {
        eventQueue.enqueue(event);
    }

    public void addSensor(ISensor sensor) {
        sensors.add(sensor);
    }

    public boolean tick() {
        if (!eventQueue.isEmpty()) {
            if (eventQueue.first().getTimestamp() >= GlobalClock.getTime()) {
                currentObject = objects.get(eventQueue.dequeue().getObjectID());
                if (currentObject.isActive()) {
                    currentObject.runLogic();
                    if (!currentObject.shouldStayActive()) {
                        objects.remove(currentObject.getID());
                    }
                } else {
                    objects.remove(currentObject.getID());
                }
                return true;
            }
        }
        return false;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {

    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        return compound;
    }
}
