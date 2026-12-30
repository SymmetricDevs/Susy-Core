package supersymmetry.api.warfare.sensors;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/**
 * Reusable transient contact-delta tracker for sensor machines.
 * <p>
 * Given fresh scan detections, the tracker maintains the current contact picture, assigns
 * {@link SensorContact.Status#ACQUIRED}/{@link SensorContact.Status#MAINTAINED} to current
 * contacts and keeps the previous scan's missing contacts as
 * {@link SensorContact.Status#LOST}. Subclasses only decide how a generic detection becomes a
 * sensor-specific immutable contact snapshot.
 * <p>
 * Two maps are swapped between scans so steady-state updates avoid reallocating the contact maps.
 * The tracker is server-side and transient; it must never be serialized.
 *
 * @param <C>
 *            concrete contact type tracked by this instance
 */
public abstract class ContactTracker<C extends SensorContact<C>> {

    private Long2ObjectOpenHashMap<C> currentContacts = new Long2ObjectOpenHashMap<>();
    private Long2ObjectOpenHashMap<C> previousContacts = new Long2ObjectOpenHashMap<>();
    private final List<C> lostContacts = new ArrayList<>();

    /**
     * Creates the sensor-specific snapshot for a detection seen in the latest scan.
     */
    protected abstract C createContact(Detection detection, SensorContact.Status status);

    /**
     * Replaces the current contact picture with the given scan detections and recomputes lost
     * contacts from the previous scan.
     */
    public void update(List<Detection> detections) {
        Long2ObjectOpenHashMap<C> next = previousContacts;
        next.clear();
        for (Detection detection : detections) {
            C previous = currentContacts.get(detection.getObjectId());
            SensorContact.Status status = previous != null ?
                    SensorContact.Status.MAINTAINED : SensorContact.Status.ACQUIRED;
            next.put(detection.getObjectId(), createContact(detection, status));
        }

        lostContacts.clear();
        for (C previous : currentContacts.values()) {
            if (!next.containsKey(previous.getObjectId())) {
                lostContacts.add(previous.withStatus(SensorContact.Status.LOST));
            }
        }

        Long2ObjectOpenHashMap<C> oldCurrent = currentContacts;
        currentContacts = next;
        previousContacts = oldCurrent;
    }

    /**
     * Clears contacts, lost contacts and the internal map reuse buffers.
     */
    public void clear() {
        currentContacts.clear();
        previousContacts.clear();
        lostContacts.clear();
    }

    /**
     * Returns a snapshot of the current contacts from the latest scan.
     */
    public Collection<C> getContacts() {
        return Collections.unmodifiableCollection(new ArrayList<>(currentContacts.values()));
    }

    /**
     * Returns contacts that were present on the previous scan but missing from the latest one.
     */
    public Collection<C> getLostContacts() {
        return Collections.unmodifiableList(new ArrayList<>(lostContacts));
    }

    public int getContactCount() {
        return currentContacts.size();
    }

    /**
     * Returns whether this tracker holds no current and no lost contacts.
     */
    public boolean isEmpty() {
        return currentContacts.isEmpty() && lostContacts.isEmpty();
    }
}
