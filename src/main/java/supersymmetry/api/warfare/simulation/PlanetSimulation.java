package supersymmetry.api.warfare.simulation;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.util.Constants;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ObjectHeapPriorityQueue;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;
import lombok.Getter;
import supersymmetry.Supersymmetry;
import supersymmetry.api.SusyLog;
import supersymmetry.api.warfare.machines.ISensor;
import supersymmetry.api.warfare.sensors.Detection;
import supersymmetry.api.warfare.sensors.DetectionChannel;
import supersymmetry.api.warfare.sensors.DetectionChannelRegistry;
import supersymmetry.api.warfare.sensors.DetectionSignature;
import supersymmetry.api.warfare.sensors.SensorProfile;

/**
 * Base implementation of a per-dimension warfare simulation.
 * <p>
 * A simulation owns all of its objects, events and its ID space. Objects and events are kept in
 * memory between saves and are only serialised when vanilla saves dirty {@link WorldSavedData}
 * instances. Loading reconstructs the exact object IDs so that every queued event keeps pointing at
 * the same object across save/load/deload cycles.
 * <p>
 * Sensors are deliberately transient: they are live machine references and re-register themselves
 * when their tile entities load.
 */
public abstract class PlanetSimulation extends WorldSavedData {

    private static final String DATA_NAME = Supersymmetry.MODID + "_SimulationData";
    private static final int DATA_VERSION = 1;

    private static final String NBT_VERSION = "dataVersion";
    private static final String NBT_NEXT_OBJECT_ID = "nextObjectID";
    private static final String NBT_OBJECTS = "Objects";
    private static final String NBT_EVENTS = "Events";

    private World world;

    /**
     * Attaches the world this simulation belongs to. Called by the simulation manager right after
     * the simulation is loaded, so simulated objects can interact with the server world.
     */
    public void setWorld(World world) {
        this.world = world;
    }

    public World getWorld() {
        return world;
    }

    /**
     * Safety cap for catch-up ticks. Normally only a handful of events are due per tick; the cap
     * prevents a malformed event from locking up the server while still allowing long overdue
     * queues to drain quickly after a load.
     */
    private static final int MAX_EVENTS_PER_TICK = 10_000;

    /**
     * Flexible and dynamic cap for how many objects to process in a tick.
     * Each object has a cost provided by their {@code getCost} method.
     * If the total cost sends a ticket over the budget the events are processed in the next tick
     */
    private static final int BUDGET = 100;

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
    private final ObjectOpenHashSet<Runnable> tickListeners = new ObjectOpenHashSet<>();
    private final ObjectArrayList<Runnable> tickListenerScratch = new ObjectArrayList<>();

    private long scanCount;
    private long lastScanTick = -1L;
    private long lastScanNanos;
    private long maxScanNanos;
    private int lastObjectsVisited;
    private int lastMaskCandidates;
    private int lastChannelChecks;
    private int lastDetections;

    /** Next ID handed out to a newly registered object. Never reused within this simulation. */
    @Getter
    private long nextObjectID = 0L;
    @Getter
    private int dataVersion = DATA_VERSION;

    public PlanetSimulation(int dimension) {
        this(DATA_NAME + dimension);
    }

    public PlanetSimulation(String name) {
        super(name);
    }

    /**
     * Returns the per-dimension data name used by this simulation's {@link WorldSavedData}.
     */
    public static String getDataName(int dimension) {
        return DATA_NAME + dimension;
    }

    /**
     * Registers a new object with this simulation. If the object has no ID yet, the simulation
     * allocates one. Objects loaded from NBT already have their ID and keep it unchanged.
     *
     * @return the ID assigned to the object
     */
    public long addObject(SimulatedObject object) {
        if (object.getID() == SimulatedObject.UNASSIGNED_ID) {
            object.assignID(nextObjectID++);
        } else {
            nextObjectID = Math.max(nextObjectID, object.getID() + 1);
        }
        objects.put(object.getID(), object);
        object.onCreation();
        markDirty();
        return object.getID();
    }

    /**
     * Registers a new object and returns it as its concrete type, so callers do not need a cast.
     *
     * @see #addObject(SimulatedObject)
     */
    public <T extends SimulatedObject> T spawn(T object) {
        addObject(object);
        return object;
    }

    /**
     * Removes an object by ID. Its ID is not reused.
     */
    public SimulatedObject removeObject(long id) {
        SimulatedObject removed = objects.remove(id);
        if (removed != null) {
            markDirty();
        }
        return removed;
    }

    /**
     * Removes an object by ID and invokes its {@link SimulatedObject#onDestroyed} hook. Used for
     * gameplay destruction such as interception or admin destruction; normal cleanup should use
     * {@link #removeObject(long)} so no destruction effects run.
     *
     * @return the destroyed object, or {@code null} if no object with that ID was present
     */
    public @Nullable SimulatedObject destroyObject(long id, @Nullable World world,
                                                   @Nullable SimulationEvent sourceEvent) {
        SimulatedObject removed = objects.remove(id);
        if (removed != null) {
            markDirty();
            removed.onDestroyed(this, world, sourceEvent);
        }
        return removed;
    }

    /**
     * Convenience overload for destruction without a causing simulation event.
     */
    public @Nullable SimulatedObject destroyObject(long id, @Nullable World world) {
        return destroyObject(id, world, null);
    }

    public SimulatedObject getObject(long id) {
        return objects.get(id);
    }

    /**
     * Returns a snapshot of the simulation's currently loaded objects.
     */
    public Collection<SimulatedObject> getObjects() {
        return Collections.unmodifiableCollection(new ArrayList<>(objects.values()));
    }

    public void addEvent(SimulationEvent event) {
        eventQueue.enqueue(event);
        markDirty();
    }

    /**
     * Convenience overload for scheduling an event caused by a simulation object at an absolute
     * global tick.
     */
    public void addEvent(long timestamp, SimulatedObject object) {
        addEvent(new SimulationEvent(timestamp, object.getID()));
    }

    /**
     * Schedules a default event for an already registered object at an absolute global tick.
     * <p>
     * The object must have been registered first, otherwise its ID would be
     * {@link SimulatedObject#UNASSIGNED_ID} and the event would point at no object.
     *
     * @throws IllegalArgumentException
     *                                  if the object has not been added to a simulation
     */
    public SimulationEvent scheduleAt(SimulatedObject object, long timestamp) {
        if (object.getID() == SimulatedObject.UNASSIGNED_ID) {
            throw new IllegalArgumentException("Cannot schedule an event for an object that is not in a simulation");
        }
        SimulationEvent event = new SimulationEvent(timestamp, object.getID());
        addEvent(event);
        return event;
    }

    /**
     * Schedules a default event for an already registered object after the given delay.
     *
     * @param delayTicks
     *                   delay in ticks from the current global time; negative values are treated as
     *                   zero
     */
    public SimulationEvent schedule(SimulatedObject object, long delayTicks) {
        return scheduleAt(object, GlobalClock.getTime() + Math.max(0L, delayTicks));
    }

    /**
     * Registers a new object and schedules its default event in one call.
     * <p>
     * This is the safe convenience path for simple objects: the object is guaranteed to have an ID
     * before the event is created, so an event cannot accidentally reference
     * {@link SimulatedObject#UNASSIGNED_ID}.
     *
     * @param delayTicks
     *                   delay in ticks from the current global time until the event fires
     * @return the registered object
     */
    public <T extends SimulatedObject> T spawn(T object, long delayTicks) {
        spawn(object);
        schedule(object, delayTicks);
        return object;
    }

    /**
     * Sensors are transient listeners owned by their tile entities. They are intentionally not
     * serialised with the simulation and are not scanned by the simulation loop; each sensor
     * queries the simulation when its own scan is due.
     */
    public void addSensor(ISensor sensor) {
        sensors.add(Objects.requireNonNull(sensor, "sensor"));
    }

    public boolean removeSensor(ISensor sensor) {
        return sensor != null && sensors.remove(sensor);
    }

    /**
     * Returns a snapshot of the simulation's currently registered transient sensors.
     */
    public Collection<ISensor> getSensors() {
        return Collections.unmodifiableCollection(new ArrayList<>(sensors));
    }

    /**
     * Queries this simulation for objects detected by the sensor at the current global tick.
     * <p>
     * The sensor decides when to call this; the simulation owns the detection query. Returns a new
     * list of detections in object iteration order, empty if the sensor profile is empty or the
     * sensor is invalid. Contact-delta tracking is left to the caller.
     */
    public List<Detection> scanSensor(ISensor sensor) {
        Objects.requireNonNull(sensor, "sensor");
        long startNanos = System.nanoTime();
        long now = GlobalClock.getTime();
        if (!sensor.isSensorValid()) {
            sensors.remove(sensor);
            recordScanStats(now, startNanos, 0, 0, 0, 0);
            return Collections.emptyList();
        }
        SensorProfile profile = sensor.getSensorProfile();
        Vec3d sensorPosition = sensor.getSensorPosition();
        if (profile == null || sensorPosition == null || profile.isEmpty()) {
            recordScanStats(now, startNanos, 0, 0, 0, 0);
            return Collections.emptyList();
        }
        long sensorMask = profile.getMask();
        List<Detection> detections = new ArrayList<>();
        int objectsVisited = 0;
        int maskCandidates = 0;
        int channelChecks = 0;
        for (SimulatedObject object : objects.values()) {
            objectsVisited++;
            if (!object.isActive()) {
                continue;
            }
            DetectionSignature signature = object.getDetectionSignature();
            long matching = sensorMask & signature.getMask();
            if (matching == 0L) {
                continue;
            }
            maskCandidates++;
            Vec3d position = object.getPos(now);
            if (position == null) {
                continue;
            }
            double dx = position.x - sensorPosition.x;
            double dy = position.y - sensorPosition.y;
            double dz = position.z - sensorPosition.z;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            DetectionChannel bestChannel = null;
            float bestSignature = 0.0F;
            long remaining = matching;
            while (remaining != 0L) {
                channelChecks++;
                int channelId = Long.numberOfTrailingZeros(remaining);
                remaining &= remaining - 1L;
                DetectionChannel channel = DetectionChannelRegistry.getByNumericId(channelId);
                if (channel == null) {
                    continue;
                }
                float signatureValue = signature.getByNumericId(channelId);
                double range = profile.getRangeByNumericId(channelId);
                float sensitivity = profile.getSensitivityByNumericId(channelId);
                if (channel.isDetected(distanceSq, range, sensitivity, signatureValue) &&
                        (bestChannel == null || signatureValue > bestSignature)) {
                    bestChannel = channel;
                    bestSignature = signatureValue;
                }
            }
            if (bestChannel != null) {
                detections.add(new Detection(object, bestChannel, bestSignature, position, now));
            }
        }
        recordScanStats(now, startNanos, objectsVisited, maskCandidates, channelChecks, detections.size());
        return detections;
    }

    /**
     * Returns a transient snapshot of recent scan work for diagnostics. Counts describe the most
     * recent {@link #scanSensor(ISensor)} call; {@code lastObjectsVisited} is every object in the
     * simulation map, while mask candidates passed the active-object and channel-mask checks.
     */
    public ScanStats getScanStats() {
        return new ScanStats(scanCount, lastScanTick, lastScanNanos, maxScanNanos,
                lastObjectsVisited, lastMaskCandidates, lastChannelChecks, lastDetections);
    }

    private void recordScanStats(long now, long startNanos, int objectsVisited, int maskCandidates,
                                 int channelChecks, int detections) {
        long durationNanos = Math.max(0L, System.nanoTime() - startNanos);
        scanCount++;
        lastScanTick = now;
        lastScanNanos = durationNanos;
        if (durationNanos > maxScanNanos) {
            maxScanNanos = durationNanos;
        }
        lastObjectsVisited = objectsVisited;
        lastMaskCandidates = maskCandidates;
        lastChannelChecks = channelChecks;
        lastDetections = detections;
    }

    private void resetScanStats() {
        scanCount = 0L;
        lastScanTick = -1L;
        lastScanNanos = 0L;
        maxScanNanos = 0L;
        lastObjectsVisited = 0;
        lastMaskCandidates = 0;
        lastChannelChecks = 0;
        lastDetections = 0;
    }

    /**
     * Snapshot of the simulation's most recent scan and maximum observed scan duration.
     */
    @Getter
    public static final class ScanStats {

        private final long scanCount;
        private final long lastScanTick;
        private final long lastScanNanos;
        private final long maxScanNanos;
        private final int lastObjectsVisited;
        private final int lastMaskCandidates;
        private final int lastChannelChecks;
        private final int lastDetections;

        ScanStats(long scanCount, long lastScanTick, long lastScanNanos, long maxScanNanos,
                  int lastObjectsVisited, int lastMaskCandidates, int lastChannelChecks, int lastDetections) {
            this.scanCount = scanCount;
            this.lastScanTick = lastScanTick;
            this.lastScanNanos = lastScanNanos;
            this.maxScanNanos = maxScanNanos;
            this.lastObjectsVisited = lastObjectsVisited;
            this.lastMaskCandidates = lastMaskCandidates;
            this.lastChannelChecks = lastChannelChecks;
            this.lastDetections = lastDetections;
        }
    }

    /**
     * Registers a transient server-thread task run once per simulation tick after event
     * processing. Used by debug helpers that do not have their own tile-entity tick; not
     * serialised.
     */
    public void addTickListener(Runnable listener) {
        tickListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public boolean removeTickListener(Runnable listener) {
        return listener != null && tickListeners.remove(listener);
    }

    /**
     * Clears transient runtime listeners and sensor registrations, for example when the owning
     * world unloads. Persisted simulation state is untouched.
     */
    public void clearTransientState() {
        sensors.clear();
        tickListeners.clear();
        tickListenerScratch.clear();
        resetScanStats();
    }

    /**
     * Processes every event that is due at the current global time.
     *
     * @return {@code true} if at least one event was processed or discarded
     */
    public boolean tick() {
        long now = GlobalClock.getTime();
        boolean changed = false;
        int processed = 0;
        int tickCost = 0;

        // The queue is a min-heap, so the earliest event is always first. Events are due when their
        // timestamp is at or before the current time
        while (!eventQueue.isEmpty() && eventQueue.first().getTimestamp() <= now && processed < MAX_EVENTS_PER_TICK &&
                tickCost < BUDGET) {
            SimulationEvent event = eventQueue.dequeue();
            processed++;
            changed = true;
            tickCost += Math.max(0, event.getCost(this));
            event.dispatch(this, world);
        }
        tickTransientListeners();
        if (changed) {
            markDirty();
        }
        return changed;
    }

    private void tickTransientListeners() {
        if (tickListeners.isEmpty()) {
            return;
        }
        tickListenerScratch.clear();
        tickListenerScratch.addAll(tickListeners);
        for (Runnable listener : tickListenerScratch) {
            if (tickListeners.contains(listener)) {
                listener.run();
            }
        }
    }

    @Override
    public void readFromNBT(@NonNull NBTTagCompound nbt) {
        objects.clear();
        eventQueue.clear();
        nextObjectID = 0L;
        resetScanStats();
        dataVersion = nbt.getInteger(NBT_VERSION);

        if (dataVersion > DATA_VERSION) {
            SusyLog.logger.warn("Simulation '{}' was saved with data version {}, loading it as version {}",
                    mapName, dataVersion, DATA_VERSION);
        }

        nextObjectID = Math.max(nextObjectID, nbt.getLong(NBT_NEXT_OBJECT_ID));

        // Objects must be loaded first so events can be validated against the restored ID map
        NBTTagList objectList = nbt.getTagList(NBT_OBJECTS, Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < objectList.tagCount(); i++) {
            SimulatedObject object = SimulatedObjectFactory.loadFromNBT(objectList.getCompoundTagAt(i));
            if (object == null) {
                continue;
            }
            if (object.getID() < 0) {
                SusyLog.logger.error("Simulation '{}' contains an object with invalid ID {}, skipping",
                        mapName, object.getID());
                continue;
            }
            objects.put(object.getID(), object);
            nextObjectID = Math.max(nextObjectID, object.getID() + 1);
        }

        NBTTagList eventList = nbt.getTagList(NBT_EVENTS, Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < eventList.tagCount(); i++) {
            SimulationEvent event = SimulationEventFactory.loadFromNBT(eventList.getCompoundTagAt(i));
            if (event == null) {
                continue;
            }
            if (!objects.containsKey(event.getObjectID())) {
                SusyLog.logger.warn("Simulation '{}' contains an event for missing object {}, discarding",
                        mapName, event.getObjectID());
                continue;
            }
            eventQueue.enqueue(event);
        }
    }

    @NonNull @Override
    public NBTTagCompound writeToNBT(@NonNull NBTTagCompound nbt) {
        nbt.setInteger(NBT_VERSION, DATA_VERSION);
        nbt.setLong(NBT_NEXT_OBJECT_ID, nextObjectID);

        List<SimulatedObject> sortedObjects = new ArrayList<>(objects.values());
        sortedObjects.sort(Comparator.comparingLong(SimulatedObject::getID));
        NBTTagList objectList = new NBTTagList();
        for (SimulatedObject object : sortedObjects) {
            objectList.appendTag(object.writeToNBT(new NBTTagCompound()));
        }
        nbt.setTag(NBT_OBJECTS, objectList);

        // Fastutil's priority queue is not iterable, so it's put in a list in priority order and
        // put the events back afterwards.
        List<SimulationEvent> sortedEvents = new ArrayList<>(eventQueue.size());
        while (!eventQueue.isEmpty()) {
            sortedEvents.add(eventQueue.dequeue());
        }
        NBTTagList eventList = new NBTTagList();
        for (SimulationEvent event : sortedEvents) {
            eventList.appendTag(event.writeToNBT(new NBTTagCompound()));
            eventQueue.enqueue(event);
        }
        nbt.setTag(NBT_EVENTS, eventList);

        return nbt;
    }
}
