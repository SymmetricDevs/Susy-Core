package supersymmetry.api.raycast;

import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import org.jspecify.annotations.Nullable;

/**
 * Reusable per-caller scratch state for bursts of raycasts.
 * <p>
 * A workspace keeps only the most recently accessed chunk for one world. It is bounded, holds no
 * global state, and is intended to be created by a caller for a single burst or tick, reused for
 * the casts in that burst, and then cleared or closed. Do not store it in static or long-lived
 * fields: it holds strong references to the cached world and chunk, and a cached chunk may become
 * stale if it is unloaded. It must not be shared by concurrent threads.
 * <p>
 * Cross-ray caching is opt-in: a workspace is only consulted by casts called with
 * {@code useCache == true}. Every cast still caches its current chunk locally, so omitting a
 * workspace does not force a chunk lookup for each traversed cell.
 */
public final class RaycastWorkspace implements AutoCloseable {

    /** World owning the cached chunk, if any. */
    @Nullable private World cachedWorld;
    /** Chunk X coordinate of the cached chunk. */
    private int cachedChunkX = Integer.MIN_VALUE;
    /** Chunk Z coordinate of the cached chunk. */
    private int cachedChunkZ = Integer.MIN_VALUE;
    /** Cached chunk, if valid. */
    @Nullable private Chunk cachedChunk;

    /**
     * Creates an empty workspace.
     */
    public RaycastWorkspace() {}

    /**
     * Clears the cached world and chunk references.
     */
    public void clear() {
        cachedWorld = null;
        cachedChunk = null;
        cachedChunkX = Integer.MIN_VALUE;
        cachedChunkZ = Integer.MIN_VALUE;
    }

    /**
     * Clears the cached world and chunk references. Equivalent to {@link #clear()}.
     */
    @Override
    public void close() {
        clear();
    }

    /**
     * Returns the chunk at the requested coordinates, loading it from the world on a cache miss or
     * if the cached chunk is no longer loaded.
     *
     * @param world
     *               world to access
     * @param chunkX
     *               chunk X coordinate
     * @param chunkZ
     *               chunk Z coordinate
     * @return the requested chunk
     */
    Chunk getChunk(World world, int chunkX, int chunkZ) {
        if (cachedWorld == world && cachedChunk != null && cachedChunk.isLoaded() &&
                cachedChunkX == chunkX && cachedChunkZ == chunkZ) {
            return cachedChunk;
        }
        Chunk chunk = world.getChunk(chunkX, chunkZ);
        cachedWorld = world;
        cachedChunkX = chunkX;
        cachedChunkZ = chunkZ;
        cachedChunk = chunk;
        return chunk;
    }
}
