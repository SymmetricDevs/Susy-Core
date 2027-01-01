package supersymmetry.api.raycast;

/**
 * Reusable output buffer for the adaptive sample points of a ballistic trajectory.
 * <p>
 * A path stores time, position, velocity, and approximate arc distance for each adaptive sample,
 * starting at the launch point and ending at the last evaluated point within the configured
 * trajectory limits. The primitive arrays grow on demand, so callers can reuse one instance across
 * many casts with {@link #clear()} to avoid per-cast allocations after the initial capacity is
 * reached.
 * <p>
 * Instances are mutable and not thread-safe.
 */
public final class BallisticPath {

    /** Default initial number of trajectory samples. */
    public static final int DEFAULT_INITIAL_CAPACITY = 64;

    /** Time since launch for each sample, in seconds. */
    private double[] times;
    /** Sample X coordinate for each sample. */
    private double[] positionsX;
    /** Sample Y coordinate for each sample. */
    private double[] positionsY;
    /** Sample Z coordinate for each sample. */
    private double[] positionsZ;
    /** Sample X velocity for each sample. */
    private double[] velocitiesX;
    /** Sample Y velocity for each sample. */
    private double[] velocitiesY;
    /** Sample Z velocity for each sample. */
    private double[] velocitiesZ;
    /** Approximate arc distance from launch for each sample. */
    private double[] distances;
    /** Number of valid samples currently stored. */
    private int size;

    /**
     * Creates an empty path with the default initial capacity.
     */
    public BallisticPath() {
        this(DEFAULT_INITIAL_CAPACITY);
    }

    /**
     * Creates an empty path with the given initial sample capacity.
     *
     * @param initialCapacity
     *                        initial number of samples; must be positive
     */
    public BallisticPath(int initialCapacity) {
        if (initialCapacity <= 0) {
            throw new IllegalArgumentException("initialCapacity must be positive: " + initialCapacity);
        }
        times = new double[initialCapacity];
        positionsX = new double[initialCapacity];
        positionsY = new double[initialCapacity];
        positionsZ = new double[initialCapacity];
        velocitiesX = new double[initialCapacity];
        velocitiesY = new double[initialCapacity];
        velocitiesZ = new double[initialCapacity];
        distances = new double[initialCapacity];
    }

    /**
     * Removes all stored samples, retaining the backing arrays for reuse.
     */
    public void clear() {
        size = 0;
    }

    /**
     * Removes samples whose time is strictly greater than {@code time}, retaining earlier samples.
     *
     * @param time cutoff time since launch, in seconds
     */
    void truncateAfter(double time) {
        while (size > 0 && times[size - 1] > time) {
            size--;
        }
    }

    /**
     * @return number of stored trajectory samples
     */
    public int size() {
        return size;
    }

    /**
     * @return whether this path contains no samples
     */
    public boolean isEmpty() {
        return size == 0;
    }

    /**
     * Appends one adaptive trajectory sample.
     *
     * @param time
     *                  time since launch, in seconds
     * @param x
     *                  trajectory X coordinate
     * @param y
     *                  trajectory Y coordinate
     * @param z
     *                  trajectory Z coordinate
     * @param velocityX
     *                  trajectory X velocity
     * @param velocityY
     *                  trajectory Y velocity
     * @param velocityZ
     *                  trajectory Z velocity
     * @param distance
     *                  approximate arc distance from launch
     */
    void addSample(double time, double x, double y, double z,
                   double velocityX, double velocityY, double velocityZ, double distance) {
        if (size == times.length) {
            grow();
        }
        int index = size++;
        times[index] = time;
        positionsX[index] = x;
        positionsY[index] = y;
        positionsZ[index] = z;
        velocitiesX[index] = velocityX;
        velocitiesY[index] = velocityY;
        velocitiesZ[index] = velocityZ;
        distances[index] = distance;
    }

    /**
     * @param index zero-based sample index
     * @return sample time since launch, in seconds
     */
    public double timeAt(int index) {
        checkIndex(index);
        return times[index];
    }

    /**
     * @param index zero-based sample index
     * @return sample X coordinate
     */
    public double xAt(int index) {
        checkIndex(index);
        return positionsX[index];
    }

    /**
     * @param index zero-based sample index
     * @return sample Y coordinate
     */
    public double yAt(int index) {
        checkIndex(index);
        return positionsY[index];
    }

    /**
     * @param index zero-based sample index
     * @return sample Z coordinate
     */
    public double zAt(int index) {
        checkIndex(index);
        return positionsZ[index];
    }

    /**
     * @param index zero-based sample index
     * @return sample X velocity
     */
    public double velocityXAt(int index) {
        checkIndex(index);
        return velocitiesX[index];
    }

    /**
     * @param index zero-based sample index
     * @return sample Y velocity
     */
    public double velocityYAt(int index) {
        checkIndex(index);
        return velocitiesY[index];
    }

    /**
     * @param index zero-based sample index
     * @return sample Z velocity
     */
    public double velocityZAt(int index) {
        checkIndex(index);
        return velocitiesZ[index];
    }

    /**
     * @param index zero-based sample index
     * @return approximate arc distance from launch at this sample
     */
    public double distanceAt(int index) {
        checkIndex(index);
        return distances[index];
    }

    /**
     * Doubles the backing arrays when the current capacity is exhausted.
     */
    private void grow() {
        int newCapacity = times.length * 2;
        times = java.util.Arrays.copyOf(times, newCapacity);
        positionsX = java.util.Arrays.copyOf(positionsX, newCapacity);
        positionsY = java.util.Arrays.copyOf(positionsY, newCapacity);
        positionsZ = java.util.Arrays.copyOf(positionsZ, newCapacity);
        velocitiesX = java.util.Arrays.copyOf(velocitiesX, newCapacity);
        velocitiesY = java.util.Arrays.copyOf(velocitiesY, newCapacity);
        velocitiesZ = java.util.Arrays.copyOf(velocitiesZ, newCapacity);
        distances = java.util.Arrays.copyOf(distances, newCapacity);
    }

    /**
     * Validates a sample index.
     *
     * @param index zero-based sample index
     */
    private void checkIndex(int index) {
        if (index < 0 || index >= size) {
            throw new IndexOutOfBoundsException("index=" + index + ", size=" + size);
        }
    }
}
