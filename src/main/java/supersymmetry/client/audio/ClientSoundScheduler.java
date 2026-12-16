package supersymmetry.client.audio;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundHandler;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.SoundEvent;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import supersymmetry.api.SusyLog;
import supersymmetry.api.sound.SoundAtmosphere;
import supersymmetry.api.sound.SoundAtmospheres;
import supersymmetry.api.sound.SoundProfile;
import supersymmetry.api.sound.SoundProfiles;
import supersymmetry.api.sound.SoundPropagationMath;
import supersymmetry.common.network.SPacketSoundEmission;

/**
 * Client-side propagation scheduler. Received emissions wait for their travel time and are then
 * played through the vanilla sound handler as a near/far crossfade.
 * <p>
 * All state is static and confined to the client thread: packets are handed over through
 * {@link Minecraft#addScheduledTask(Runnable)}, and playback is driven from {@link #onClientTick}.
 * The queue and the number of simultaneously active layers are capped so a burst of emissions
 * cannot exhaust the vanilla sound channels.
 */
@SideOnly(Side.CLIENT)
public final class ClientSoundScheduler {

    /** Maximum number of emissions waiting for their arrival tick. */
    static final int MAX_QUEUED_SOUNDS = 128;
    /** Maximum number of due emissions played in a single client tick. */
    static final int MAX_DUE_PER_TICK = 8;
    /** Maximum number of near/far layers kept alive at once. */
    static final int MAX_ACTIVE_LAYERS = 64;
    /** Maximum number of distinct unknown profile ids logged, to avoid log spam. */
    static final int MAX_UNKNOWN_PROFILE_LOGS = 16;

    /** Extra range allowed at receipt time so a sound can still arrive if the listener approaches. */
    static final double RANGE_MARGIN = 64.0D;
    /** Overall gain below which a due emission is not played at all. */
    static final double MIN_AUDIBLE_GAIN = 0.01D;
    /** Layer gain below which that near or far layer is skipped. */
    static final double MIN_LAYER_GAIN = 0.01D;

    /** Emissions waiting for their arrival tick, ordered by arrival. */
    private static final PriorityQueue<ScheduledSound> QUEUE = new PriorityQueue<>(
            Comparator.comparingLong(ScheduledSound::arrivalTick));
    /** Layers handed to the sound handler that have not finished playing yet. */
    private static final List<PropagatedSound> ACTIVE = new ArrayList<>();
    /** Profile ids already reported as unknown, so each id is logged only once. */
    private static final Set<ResourceLocation> UNKNOWN_PROFILES = new HashSet<>();

    /** Monotonically increasing client tick counter used as the scheduler's time base. */
    private static long clientTick;
    /** World the scheduler last saw; a change clears all queued and active sounds. */
    private static World lastWorld;

    private ClientSoundScheduler() {}

    /**
     * Accepts an emission received from the server and enqueues it at its computed arrival tick.
     * Emissions for another dimension, unknown profiles, silent atmospheres and sources beyond the
     * audible range are dropped. Must run on the client thread.
     *
     * @param packet
     *               decoded emission packet
     */
    public static void receive(SPacketSoundEmission packet) {
        Minecraft mc = Minecraft.getMinecraft();
        syncWorld(mc);
        EntityPlayerSP player = mc.player;
        World world = mc.world;
        if (player == null || world == null) {
            return;
        }
        if (packet.dimension != world.provider.getDimension()) {
            return;
        }

        SoundProfile profile = SoundProfiles.get(packet.profileId);
        if (profile == null) {
            logUnknownProfile(packet.profileId);
            return;
        }

        SoundAtmosphere atmosphere = SoundAtmospheres.get(packet.dimension);
        if (atmosphere.silent()) {
            return;
        }

        double range = profile.maxRange() + RANGE_MARGIN;
        double distanceSq = player.getDistanceSq(packet.posX, packet.posY, packet.posZ);
        if (distanceSq > range * range) {
            return;
        }

        double distance = Math.sqrt(distanceSq);
        int delay = SoundPropagationMath.travelDelayTicks(distance, atmosphere.speedOfSound());
        enqueue(new ScheduledSound(
                profile,
                packet.posX,
                packet.posY,
                packet.posZ,
                packet.loudness,
                atmosphere.highFrequencyAbsorption(),
                distanceSq,
                clientTick + delay));
    }

    /**
     * Advances the scheduler once per client tick. A world change clears the queue and stops active
     * layers, then due emissions are played up to {@link #MAX_DUE_PER_TICK} at a time.
     *
     * @param event
     *              client tick event
     */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        syncWorld(mc);

        clientTick++;
        if (mc.world == null || mc.player == null) {
            return;
        }
        if (QUEUE.isEmpty() && ACTIVE.isEmpty()) {
            return;
        }

        pruneActive(mc.getSoundHandler());
        int played = 0;
        while (played < MAX_DUE_PER_TICK && !QUEUE.isEmpty() && QUEUE.peek().arrivalTick() <= clientTick) {
            ScheduledSound sound = QUEUE.poll();
            if (play(mc, sound)) {
                played++;
            }
        }
    }

    /**
     * Adds an emission to the queue, evicting the least important queued emission when the queue is
     * full and the new emission is more important.
     *
     * @param sound
     *              emission to schedule
     */
    static void enqueue(ScheduledSound sound) {
        if (QUEUE.size() >= MAX_QUEUED_SOUNDS) {
            ScheduledSound worst = worstQueued();
            if (worst == null || !sound.isMoreImportantThan(worst)) {
                return;
            }
            QUEUE.remove(worst);
        }
        QUEUE.add(sound);
    }

    /**
     * Finds the least important queued emission using the same ordering as {@link #enqueue}.
     *
     * @return least important queued emission, or {@code null} when the queue is empty
     */
    private static ScheduledSound worstQueued() {
        ScheduledSound worst = null;
        for (ScheduledSound candidate : QUEUE) {
            if (worst == null || !candidate.isMoreImportantThan(worst)) {
                worst = candidate;
            }
        }
        return worst;
    }

    /**
     * Re-evaluates a due emission at its arrival time and plays its near and far layers. The
     * distance is recomputed because the listener may have moved while the sound was travelling.
     *
     * @param mc
     *              client instance
     * @param sound
     *              due emission
     * @return whether the emission was audible; individual layers may still be skipped by the
     *         active-layer cap
     */
    private static boolean play(Minecraft mc, ScheduledSound sound) {
        EntityPlayerSP player = mc.player;
        if (player == null || mc.world == null) {
            return false;
        }

        SoundProfile profile = sound.profile();
        double distance = Math.sqrt(sound.distanceSq(player));
        if (distance > profile.maxRange() || distance < profile.minRange()) {
            return false;
        }

        double overallGain = SoundPropagationMath.overallGain(profile, distance, sound.loudness());
        if (overallGain < MIN_AUDIBLE_GAIN) {
            return false;
        }

        double nearWeight = SoundPropagationMath.nearWeight(sound.highFrequencyAbsorption(), distance);
        double nearGain = overallGain * nearWeight;
        double farGain = overallGain * (1.0D - nearWeight);

        SoundHandler handler = mc.getSoundHandler();
        playLayer(handler, sound, profile.nearSound(), profile.category(), nearGain, distance);
        playLayer(handler, sound, profile.farSound(), profile.category(), farGain, distance);
        return true;
    }

    /**
     * Plays a single near or far layer if its gain is significant and the active-layer cap allows
     * it. The vanilla volume is chosen so the linear attenuation at the listener's distance yields
     * the requested gain.
     *
     * @param handler
     *                 client sound handler
     * @param sound
     *                 emission being played
     * @param event
     *                 sound event for this layer
     * @param category
     *                 sound category used by the volume sliders
     * @param gain
     *                 desired gain at the listener distance
     * @param distance
     *                 listener distance in blocks
     */
    private static void playLayer(SoundHandler handler, ScheduledSound sound, SoundEvent event, SoundCategory category,
                                  double gain, double distance) {
        if (gain < MIN_LAYER_GAIN || ACTIVE.size() >= MAX_ACTIVE_LAYERS) {
            return;
        }

        float volume = SoundPropagationMath.attenuationVolume(gain, distance);
        if (volume <= 0.0F) {
            return;
        }

        PropagatedSound layer = new PropagatedSound(event, category, sound.x(), sound.y(), sound.z(), volume);
        handler.playSound(layer);
        ACTIVE.add(layer);
    }

    /**
     * Drops layers the sound handler is no longer playing, freeing slots for new emissions.
     *
     * @param handler
     *                client sound handler
     */
    private static void pruneActive(SoundHandler handler) {
        ACTIVE.removeIf(sound -> !handler.isSoundPlaying(sound));
    }

    /**
     * Detects a world change and clears all scheduler state when one happens.
     *
     * @param mc
     *           client instance
     */
    private static void syncWorld(Minecraft mc) {
        World world = mc.world;
        if (world != lastWorld) {
            clear(mc);
            lastWorld = world;
        }
    }

    /**
     * Clears the queue and stops all active layers.
     *
     * @param mc
     *           client instance
     */
    private static void clear(Minecraft mc) {
        QUEUE.clear();
        if (!ACTIVE.isEmpty()) {
            SoundHandler handler = mc.getSoundHandler();
            for (PropagatedSound sound : ACTIVE) {
                handler.stopSound(sound);
            }
            ACTIVE.clear();
        }
    }

    /**
     * Logs an unknown profile id once, up to {@link #MAX_UNKNOWN_PROFILE_LOGS} distinct ids.
     *
     * @param id
     *           unknown profile id
     */
    private static void logUnknownProfile(ResourceLocation id) {
        if (id == null || UNKNOWN_PROFILES.size() >= MAX_UNKNOWN_PROFILE_LOGS) {
            return;
        }
        if (UNKNOWN_PROFILES.add(id)) {
            SusyLog.logger.warn("Unknown propagated sound profile '{}'; ignoring emission", id);
        }
    }

    /**
     * An emission waiting for its arrival tick, together with the listener distance snapshot used
     * for queue prioritisation.
     *
     * @param profile
     *                                resolved sound profile
     * @param x
     *                                source x coordinate
     * @param y
     *                                source y coordinate
     * @param z
     *                                source z coordinate
     * @param loudness
     *                                emission-specific loudness scale
     * @param highFrequencyAbsorption
     *                                atmosphere absorption used for the near/far crossfade
     * @param distanceSq
     *                                listener distance squared at receipt time
     * @param arrivalTick
     *                                client tick at which the emission becomes audible
     */
    record ScheduledSound(SoundProfile profile, double x, double y, double z, double loudness,
                          double highFrequencyAbsorption, double distanceSq, long arrivalTick) {

        /**
         * Computes the current squared distance from the listener to the source.
         *
         * @param player
         *               client player
         * @return squared distance in blocks
         */
        double distanceSq(EntityPlayerSP player) {
            return player.getDistanceSq(x, y, z);
        }

        /**
         * Compares importance for queue eviction: higher profile priority first, then louder, then
         * closer.
         *
         * @param other
         *              emission to compare against
         * @return whether this emission should be kept over {@code other}
         */
        boolean isMoreImportantThan(ScheduledSound other) {
            int priority = profile.priority();
            int otherPriority = other.profile().priority();
            if (priority != otherPriority) {
                return priority > otherPriority;
            }
            if (loudness != other.loudness) {
                return loudness > other.loudness;
            }
            return distanceSq < other.distanceSq;
        }
    }
}
