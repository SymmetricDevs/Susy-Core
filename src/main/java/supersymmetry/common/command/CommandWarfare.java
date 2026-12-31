package supersymmetry.common.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import gregtech.api.GTValues;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import supersymmetry.api.warfare.machines.ISensor;
import supersymmetry.api.warfare.sensors.Detection;
import supersymmetry.api.warfare.sensors.DetectionChannel;
import supersymmetry.api.warfare.sensors.DetectionChannelRegistry;
import supersymmetry.api.warfare.sensors.DetectionSignature;
import supersymmetry.api.warfare.sensors.ITrajectoryProvider;
import supersymmetry.api.warfare.sensors.SensorProfile;
import supersymmetry.api.warfare.simulation.GlobalClock;
import supersymmetry.api.warfare.simulation.PlanetSimulation;
import supersymmetry.api.warfare.simulation.SimulatedObject;
import supersymmetry.common.metatileentities.multi.warfare.MetaTileEntityRadar;
import supersymmetry.common.metatileentities.multi.warfare.MetaTileEntityRadar.RadarContact;
import supersymmetry.common.warfare.simulations.DebugSimulationEvent;
import supersymmetry.common.warfare.simulations.SimulatedTestTarget;
import supersymmetry.common.warfare.simulations.Simulations;

/**
 * Admin diagnostics for warfare detection channels, simulated objects, sensors and test targets.
 * <p>
 * Usage: {@code /susywarfare channels | objects | sensors | scanstats | contacts <x y z> |
 * radar range <x y z> <range> | event <objectId> [delay] | destroy <objectId> |
 * testtarget spawn <channel> <signature> [lifetime] [vx vy vz] |
 * testtarget clear | probe <channel> <range> <ticks> [interval] | stress targets <count>}.
 */
public class CommandWarfare extends CommandBase {

    private static final long DEFAULT_TEST_TARGET_LIFETIME = 200L;
    private static final long DEFAULT_PROBE_INTERVAL = 10L;
    private static final int MAX_STRESS_TARGETS = 1000;
    private static final long DEFAULT_STRESS_TARGET_LIFETIME = 600L;
    private static final double STRESS_TARGET_SPACING = 4.0D;
    private static final float STRESS_RADAR_SIGNATURE = 0.05F;
    private static final float STRESS_IR_SIGNATURE = 0.2F;

    @Override
    public @NonNull String getName() {
        return "susywarfare";
    }

    @Override
    public @NonNull String getUsage(@NonNull ICommandSender sender) {
        return "susy.command.warfare.usage";
    }

    @Override
    public @NonNull List<String> getTabCompletions(@NonNull MinecraftServer server, @NonNull ICommandSender sender,
                                                   String[] args, @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "channels", "objects", "sensors", "scanstats",
                    "contacts", "radar", "event", "destroy", "testtarget", "probe", "stress");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("event") || args[0].equalsIgnoreCase("destroy"))) {
            PlanetSimulation simulation = Simulations.get(sender.getEntityWorld());
            if (simulation == null) {
                return Collections.emptyList();
            }
            List<String> ids = new ArrayList<>();
            for (SimulatedObject object : simulation.getObjects()) {
                ids.add(Long.toString(object.getID()));
            }
            return getListOfStringsMatchingLastWord(args, ids);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("testtarget")) {
            return getListOfStringsMatchingLastWord(args, "spawn", "clear");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("stress")) {
            return getListOfStringsMatchingLastWord(args, "targets");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("radar")) {
            return getListOfStringsMatchingLastWord(args, "range");
        }
        if ((args.length == 3 && args[0].equalsIgnoreCase("testtarget") &&
                args[1].equalsIgnoreCase("spawn")) ||
                (args.length == 2 && args[0].equalsIgnoreCase("probe"))) {
            List<String> ids = new ArrayList<>();
            for (DetectionChannel channel : DetectionChannelRegistry.getAll()) {
                ids.add(channel.getId().toString());
            }
            return getListOfStringsMatchingLastWord(args, ids);
        }
        return Collections.emptyList();
    }

    @Override
    public void execute(@NonNull MinecraftServer server, @NonNull ICommandSender sender,
                        String[] args) throws CommandException {
        if (args.length == 0) {
            sender.sendMessage(new TextComponentTranslation(getUsage(sender)));
            return;
        }
        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "channels":
                listChannels(sender);
                break;
            case "objects":
                listObjects(sender);
                break;
            case "sensors":
                listSensors(sender);
                break;
            case "scanstats":
                listScanStats(sender);
                break;
            case "contacts":
                listRadarContacts(sender, args);
                break;
            case "radar":
                handleRadar(sender, args);
                break;
            case "event":
                handleEvent(sender, args);
                break;
            case "destroy":
                handleDestroy(sender, args);
                break;
            case "testtarget":
                handleTestTarget(sender, args);
                break;
            case "probe":
                handleProbe(sender, args);
                break;
            case "stress":
                handleStress(sender, args);
                break;
            default:
                sender.sendMessage(new TextComponentTranslation(getUsage(sender)));
                break;
        }
    }

    /**
     * Lists every registered detection channel with its dense numeric id.
     */
    private static void listChannels(ICommandSender sender) {
        Collection<DetectionChannel> channels = DetectionChannelRegistry.getAll();
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.channels.header",
                channels.size()));
        for (DetectionChannel channel : channels) {
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.channels.entry",
                    channel.getNumericId(), channel.getId().toString()));
        }
    }

    /**
     * Lists every loaded simulated object with position, detection signature and trajectory
     * availability.
     */
    private static void listObjects(ICommandSender sender) {
        Collection<PlanetSimulation> loaded = Simulations.getLoadedSimulations();
        if (loaded.isEmpty()) {
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.objects.empty"));
            return;
        }

        long now = GlobalClock.getTime();
        List<PlanetSimulation> simulations = new ArrayList<>(loaded);
        simulations.sort(Comparator.comparingInt(simulation -> simulation.getWorld() == null ?
                Integer.MAX_VALUE : simulation.getWorld().provider.getDimension()));
        for (PlanetSimulation simulation : simulations) {
            int dimension = simulation.getWorld() == null ? -1 :
                    simulation.getWorld().provider.getDimension();
            Collection<SimulatedObject> objects = simulation.getObjects();
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.objects.simulation",
                    dimension, objects.size()));

            List<SimulatedObject> sortedObjects = new ArrayList<>(objects);
            sortedObjects.sort(Comparator.comparingLong(SimulatedObject::getID));
            for (SimulatedObject object : sortedObjects) {
                Vec3d position = object.getPos(now);
                boolean hasTrajectory = object instanceof ITrajectoryProvider provider &&
                        provider.getTrajectory() != null;
                sender.sendMessage(new TextComponentTranslation("susy.command.warfare.objects.entry",
                        object.getID(),
                        object.getType(),
                        formatPosition(position),
                        describeSignature(object.getDetectionSignature()),
                        hasTrajectory));
            }
        }
    }

    /**
     * Schedules a harmless debug event for an object ID, optionally delayed by a number of ticks.
     */
    private static void handleEvent(ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 2 || args.length > 3) {
            throw new CommandException("susy.command.warfare.usage");
        }
        long objectId = parseLongArg(args[1]);
        if (objectId < 0L) {
            throw new CommandException("susy.command.warfare.error.invalid_number", args[1]);
        }
        long delay = 0L;
        if (args.length == 3) {
            delay = parseLongArg(args[2]);
            if (delay < 0L) {
                throw new CommandException("susy.command.warfare.error.invalid_ticks", args[2]);
            }
        }
        PlanetSimulation simulation = getSimulation(sender);
        long timestamp = GlobalClock.getTime() + delay;
        simulation.addEvent(new DebugSimulationEvent(timestamp, objectId));
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.event.scheduled",
                objectId, timestamp, delay));
    }

    /**
     * Destroys a simulated object by ID through the destruction hook path.
     */
    private static void handleDestroy(ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 2) {
            throw new CommandException("susy.command.warfare.usage");
        }
        long objectId = parseLongArg(args[1]);
        if (objectId < 0L) {
            throw new CommandException("susy.command.warfare.error.invalid_number", args[1]);
        }
        PlanetSimulation simulation = getSimulation(sender);
        SimulatedObject removed = simulation.destroyObject(objectId, sender.getEntityWorld());
        if (removed == null) {
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.destroy.not_found",
                    objectId));
            return;
        }
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.destroy.removed",
                removed.getID(), removed.getType()));
    }

    /**
     * Handles {@code testtarget spawn} and {@code testtarget clear}.
     */
    private static void handleTestTarget(ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 2) {
            throw new CommandException("susy.command.warfare.usage");
        }
        if (args[1].equalsIgnoreCase("clear")) {
            clearTestTargets(sender);
            return;
        }
        if (!args[1].equalsIgnoreCase("spawn") || args.length < 4 || args.length > 8) {
            throw new CommandException("susy.command.warfare.usage");
        }

        DetectionChannel channel = DetectionChannelRegistry.resolve(args[2]);
        if (channel == null) {
            throw new CommandException("susy.command.warfare.error.invalid_channel", args[2]);
        }
        float signatureValue = parseFloatArg(args[3]);
        if (!Float.isFinite(signatureValue) || signatureValue <= 0.0F) {
            throw new CommandException("susy.command.warfare.error.invalid_signature", args[3]);
        }
        long lifetime = DEFAULT_TEST_TARGET_LIFETIME;
        if (args.length >= 5) {
            lifetime = parseLongArg(args[4]);
            if (lifetime < 0L) {
                throw new CommandException("susy.command.warfare.error.invalid_lifetime", args[4]);
            }
        }

        Vec3d velocity = Vec3d.ZERO;
        if (args.length == 8) {
            velocity = new Vec3d(parseDoubleArg(args[5]),
                    parseDoubleArg(args[6]),
                    parseDoubleArg(args[7]));
        } else if (args.length == 6 || args.length == 7) {
            throw new CommandException("susy.command.warfare.usage");
        }

        PlanetSimulation simulation = getSimulation(sender);
        DetectionSignature signature = DetectionSignature.builder()
                .set(channel, signatureValue)
                .build();
        Vec3d position = sender.getPositionVector();
        SimulatedTestTarget target = new SimulatedTestTarget(position, signature, velocity, lifetime);
        if (lifetime > 0L) {
            simulation.spawn(target, lifetime);
        } else {
            simulation.spawn(target);
        }
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.testtarget.spawned",
                target.getID(),
                channel.getId().toString(),
                signatureValue,
                lifetime,
                formatPosition(position)));
    }

    /**
     * Lists every currently registered sensor with its scan schedule.
     */
    private static void listSensors(ICommandSender sender) {
        Collection<PlanetSimulation> loaded = Simulations.getLoadedSimulations();
        if (loaded.isEmpty()) {
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.sensors.empty"));
            return;
        }
        List<PlanetSimulation> simulations = new ArrayList<>(loaded);
        simulations.sort(Comparator.comparingInt(simulation -> simulation.getWorld() == null ?
                Integer.MAX_VALUE : simulation.getWorld().provider.getDimension()));
        boolean any = false;
        for (PlanetSimulation simulation : simulations) {
            Collection<ISensor> sensors = simulation.getSensors();
            if (sensors.isEmpty()) {
                continue;
            }
            any = true;
            int dimension = simulation.getWorld() == null ? -1 :
                    simulation.getWorld().provider.getDimension();
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.sensors.simulation",
                    dimension, sensors.size()));
            for (ISensor sensor : sensors) {
                sender.sendMessage(new TextComponentTranslation("susy.command.warfare.sensors.entry",
                        sensor.getClass().getSimpleName(),
                        formatPosition(sensor.getSensorPosition()),
                        sensor.getScanIntervalTicks(),
                        sensor.getNextScanTick()));
            }
        }
        if (!any) {
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.sensors.empty"));
        }
    }

    /**
     * Lists recent scan work counters for every loaded simulation.
     */
    private static void listScanStats(ICommandSender sender) {
        Collection<PlanetSimulation> loaded = Simulations.getLoadedSimulations();
        if (loaded.isEmpty()) {
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.scanstats.empty"));
            return;
        }
        List<PlanetSimulation> simulations = new ArrayList<>(loaded);
        simulations.sort(Comparator.comparingInt(simulation -> simulation.getWorld() == null ?
                Integer.MAX_VALUE : simulation.getWorld().provider.getDimension()));
        for (PlanetSimulation simulation : simulations) {
            int dimension = simulation.getWorld() == null ? -1 :
                    simulation.getWorld().provider.getDimension();
            PlanetSimulation.ScanStats stats = simulation.getScanStats();
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.scanstats.simulation",
                    dimension, stats.getScanCount()));
            if (stats.getScanCount() == 0L) {
                sender.sendMessage(new TextComponentTranslation("susy.command.warfare.scanstats.no_scans"));
                continue;
            }
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.scanstats.entry",
                    stats.getLastScanTick(),
                    stats.getLastObjectsVisited(),
                    stats.getLastMaskCandidates(),
                    stats.getLastChannelChecks(),
                    stats.getLastDetections(),
                    formatDurationNanos(stats.getLastScanNanos()),
                    formatDurationNanos(stats.getMaxScanNanos())));
        }
    }

    /**
     * Lists the current and just-lost contacts of the radar controller at the given position.
     */
    private static void listRadarContacts(ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 4) {
            throw new CommandException("susy.command.warfare.usage");
        }
        BlockPos pos = parseBlockPosArgs(args, 1);
        MetaTileEntityRadar radar = findRadar(sender, pos);
        ITextComponent status = new TextComponentTranslation(radar.isRadarActive() ?
                "susy.command.warfare.contacts.active" : "susy.command.warfare.contacts.inactive");
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.contacts.header",
                formatBlockPos(pos), status, formatNumber(radar.getEffectiveRadarRange()),
                formatNumber(radar.getRadarRange()), radar.getContacts().size()));
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.contacts.scan",
                formatTick(radar.getLastScanTick()),
                formatTick(radar.getNextScanTick()),
                formatTier(radar.getEmitterTier()),
                formatTier(radar.getSensorTier()),
                formatNumber(radar.getRadarSensitivity()),
                radar.getScanEnergyCost(),
                formatNumber(radar.getHeightRangeMultiplier())));

        List<RadarContact> contacts = new ArrayList<>(radar.getContacts());
        contacts.sort(Comparator.comparingLong(RadarContact::getObjectId));
        if (contacts.isEmpty()) {
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.contacts.none"));
        }
        for (RadarContact contact : contacts) {
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.contacts.entry",
                    contact.getStatus(),
                    contact.getObjectId(),
                    contact.getChannel().getId().toString(),
                    formatPosition(contact.getPosition()),
                    contact.getSignature(),
                    contact.getTimestamp()));
        }

        List<RadarContact> lost = new ArrayList<>(radar.getLostContacts());
        lost.sort(Comparator.comparingLong(RadarContact::getObjectId));
        for (RadarContact contact : lost) {
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.contacts.lost",
                    contact.getObjectId(),
                    contact.getChannel().getId().toString(),
                    formatPosition(contact.getPosition()),
                    contact.getSignature(),
                    contact.getTimestamp()));
        }
    }

    /**
     * Updates the persisted radar range for the controller at the given position.
     */
    private static void handleRadar(ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 6 || !args[1].equalsIgnoreCase("range")) {
            throw new CommandException("susy.command.warfare.usage");
        }
        BlockPos pos = parseBlockPosArgs(args, 2);
        double range = parseDoubleArg(args[5]);
        if (!Double.isFinite(range) || range <= 0.0D) {
            throw new CommandException("susy.command.warfare.error.invalid_range", args[5]);
        }
        MetaTileEntityRadar radar = findRadar(sender, pos);
        radar.setRadarRange(range);
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.radar.range_set",
                formatBlockPos(pos), formatNumber(range), formatNumber(radar.getEffectiveRadarRange())));
    }

    private static MetaTileEntityRadar findRadar(ICommandSender sender, BlockPos pos) throws CommandException {
        TileEntity tileEntity = sender.getEntityWorld().getTileEntity(pos);
        if (tileEntity instanceof IGregTechTileEntity holder &&
                holder.getMetaTileEntity() instanceof MetaTileEntityRadar radar) {
            return radar;
        }
        throw new CommandException("susy.command.warfare.error.not_radar", formatBlockPos(pos));
    }

    /**
     * Spawns a deterministic grid of static test targets around the sender for scan stress tests.
     */
    private static void handleStress(ICommandSender sender, String[] args) throws CommandException {
        if (args.length != 3 || !args[1].equalsIgnoreCase("targets")) {
            throw new CommandException("susy.command.warfare.usage");
        }
        long parsedCount = parseLongArg(args[2]);
        if (parsedCount < 1L || parsedCount > MAX_STRESS_TARGETS) {
            throw new CommandException("susy.command.warfare.error.invalid_count",
                    args[2], MAX_STRESS_TARGETS);
        }
        int count = (int) parsedCount;
        PlanetSimulation simulation = getSimulation(sender);
        Vec3d center = sender.getPositionVector();
        DetectionSignature signature = DetectionSignature.builder()
                .set(DetectionChannelRegistry.RADAR, STRESS_RADAR_SIGNATURE)
                .set(DetectionChannelRegistry.IR, STRESS_IR_SIGNATURE)
                .build();
        int side = (int) Math.ceil(Math.sqrt((double) count));
        for (int i = 0; i < count; i++) {
            int column = i % side;
            int row = i / side;
            double x = center.x + (column - (side - 1) * 0.5D) * STRESS_TARGET_SPACING;
            double z = center.z + (row - (side - 1) * 0.5D) * STRESS_TARGET_SPACING;
            SimulatedTestTarget target = new SimulatedTestTarget(
                    new Vec3d(x, center.y, z), signature, Vec3d.ZERO, DEFAULT_STRESS_TARGET_LIFETIME);
            simulation.spawn(target, DEFAULT_STRESS_TARGET_LIFETIME);
        }
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.stress.spawned",
                count, formatPosition(center), DEFAULT_STRESS_TARGET_LIFETIME));
    }

    /**
     * Registers a temporary debug probe sensor at the sender's position.
     */
    private static void handleProbe(ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 4 || args.length > 5) {
            throw new CommandException("susy.command.warfare.usage");
        }
        DetectionChannel channel = DetectionChannelRegistry.resolve(args[1]);
        if (channel == null) {
            throw new CommandException("susy.command.warfare.error.invalid_channel", args[1]);
        }
        double range = parseDoubleArg(args[2]);
        if (!Double.isFinite(range) || range <= 0.0D) {
            throw new CommandException("susy.command.warfare.error.invalid_range", args[2]);
        }
        long ticks = parseLongArg(args[3]);
        if (ticks <= 0L) {
            throw new CommandException("susy.command.warfare.error.invalid_ticks", args[3]);
        }
        long interval = DEFAULT_PROBE_INTERVAL;
        if (args.length >= 5) {
            interval = parseLongArg(args[4]);
            if (interval < 1L) {
                throw new CommandException("susy.command.warfare.error.invalid_interval", args[4]);
            }
        }
        PlanetSimulation simulation = getSimulation(sender);
        Vec3d position = sender.getPositionVector();
        ProbeSensor probe = new ProbeSensor(simulation, position, channel, range, ticks, interval, sender);
        simulation.addSensor(probe);
        simulation.addTickListener(probe);
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.probe.registered",
                channel.getId().toString(), range, ticks, interval, formatPosition(position)));
    }

    /**
     * Removes every test target from the sender's current dimension simulation.
     */
    private static void clearTestTargets(ICommandSender sender) throws CommandException {
        PlanetSimulation simulation = getSimulation(sender);
        int removed = 0;
        for (SimulatedObject object : simulation.getObjects()) {
            if (object instanceof SimulatedTestTarget) {
                simulation.removeObject(object.getID());
                removed++;
            }
        }
        sender.sendMessage(new TextComponentTranslation("susy.command.warfare.testtarget.cleared",
                removed));
    }

    private static PlanetSimulation getSimulation(ICommandSender sender) throws CommandException {
        PlanetSimulation simulation = Simulations.get(sender.getEntityWorld());
        if (simulation == null) {
            throw new CommandException("susy.command.warfare.error.no_simulation");
        }
        return simulation;
    }

    private static float parseFloatArg(String value) throws CommandException {
        try {
            return Float.parseFloat(value);
        } catch (NumberFormatException e) {
            throw new CommandException("susy.command.warfare.error.invalid_number", value);
        }
    }

    private static double parseDoubleArg(String value) throws CommandException {
        try {
            return Double.parseDouble(value);
        } catch (NumberFormatException e) {
            throw new CommandException("susy.command.warfare.error.invalid_number", value);
        }
    }

    private static long parseLongArg(String value) throws CommandException {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            throw new CommandException("susy.command.warfare.error.invalid_number", value);
        }
    }

    private static int parseIntArg(String value) throws CommandException {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            throw new CommandException("susy.command.warfare.error.invalid_number", value);
        }
    }

    private static BlockPos parseBlockPosArgs(String[] args, int offset) throws CommandException {
        return new BlockPos(parseIntArg(args[offset]), parseIntArg(args[offset + 1]),
                parseIntArg(args[offset + 2]));
    }

    private static String formatBlockPos(BlockPos pos) {
        return String.format(Locale.ROOT, "(%d, %d, %d)", pos.getX(), pos.getY(), pos.getZ());
    }

    private static String formatPosition(Vec3d position) {
        return String.format(Locale.ROOT, "(%.2f, %.2f, %.2f)",
                position.x, position.y, position.z);
    }

    private static ITextComponent formatTick(long tick) {
        return tick < 0L ? new TextComponentTranslation("susy.command.warfare.never") :
                new TextComponentString(Long.toString(tick));
    }

    private static String formatDurationNanos(long nanos) {
        return String.format(Locale.ROOT, "%.3f ms", nanos / 1_000_000.0D);
    }

    private static String formatNumber(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String formatTier(int tier) {
        return tier > 0 && tier < GTValues.VN.length ? GTValues.VN[tier] : "none";
    }

    private static String describeDetections(Collection<Detection> detections) {
        if (detections.isEmpty()) {
            return "none";
        }
        StringBuilder builder = new StringBuilder();
        for (Detection detection : detections) {
            if (!builder.isEmpty()) {
                builder.append("; ");
            }
            builder.append('#')
                    .append(detection.getObjectId())
                    .append('[')
                    .append(detection.getChannel().getId())
                    .append('=')
                    .append(detection.getSignature())
                    .append("]@")
                    .append(formatPosition(detection.getPosition()));
        }
        return builder.toString();
    }

    private static String describeSignature(DetectionSignature signature) {
        if (signature.isEmpty()) {
            return "none";
        }
        StringBuilder builder = new StringBuilder();
        long mask = signature.getMask();
        while (mask != 0L) {
            int numericId = Long.numberOfTrailingZeros(mask);
            mask &= mask - 1L;
            DetectionChannel channel = DetectionChannelRegistry.getByNumericId(numericId);
            if (channel == null) {
                continue;
            }
            if (!builder.isEmpty()) {
                builder.append(", ");
            }
            builder.append(channel.getId()).append('=').append(signature.getByNumericId(numericId));
        }
        return builder.isEmpty() ? "none" : builder.toString();
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    private static final class ProbeSensor implements ISensor, Runnable {

        /** Server-thread sequence used to stagger probes registered on the same tick. */
        private static long registrationCounter = 0L;

        private final PlanetSimulation simulation;
        private final Vec3d position;
        private final SensorProfile profile;
        private final long intervalTicks;
        private final long startTick;
        private final long lifetimeTicks;
        private final ICommandSender sender;
        private final Long2ObjectOpenHashMap<Detection> previousContacts = new Long2ObjectOpenHashMap<>();
        private final Long2ObjectOpenHashMap<Detection> currentContacts = new Long2ObjectOpenHashMap<>();
        private long nextScanTick;

        ProbeSensor(PlanetSimulation simulation, Vec3d position, DetectionChannel channel, double range,
                    long lifetimeTicks, long intervalTicks, ICommandSender sender) {
            this.simulation = simulation;
            this.position = position;
            this.profile = SensorProfile.builder().withChannel(channel, range).build();
            this.intervalTicks = intervalTicks;
            this.startTick = GlobalClock.getTime();
            this.lifetimeTicks = lifetimeTicks;
            this.sender = sender;
            long registration = registrationCounter++;
            long stagger = intervalTicks > 1L ? registration % intervalTicks : 0L;
            this.nextScanTick = GlobalClock.getTime() + 1L + stagger;
        }

        @Override
        public Vec3d getSensorPosition() {
            return position;
        }

        @Override
        public SensorProfile getSensorProfile() {
            return profile;
        }

        @Override
        public long getScanIntervalTicks() {
            return intervalTicks;
        }

        @Override
        public long getNextScanTick() {
            return nextScanTick;
        }

        @Override
        public boolean isSensorValid() {
            return GlobalClock.getTime() - startTick <= lifetimeTicks;
        }

        @Override
        public void run() {
            long now = GlobalClock.getTime();
            if (!isSensorValid()) {
                simulation.removeSensor(this);
                simulation.removeTickListener(this);
                sender.sendMessage(new TextComponentTranslation("susy.command.warfare.probe.expired"));
                return;
            }
            if (now < nextScanTick) {
                return;
            }
            nextScanTick = now + intervalTicks;
            List<Detection> detections = simulation.scanSensor(this);
            List<Detection> acquired = new ArrayList<>();
            List<Detection> lost = new ArrayList<>();
            List<Detection> maintained = new ArrayList<>();
            currentContacts.clear();
            for (Detection detection : detections) {
                long objectId = detection.getObjectId();
                currentContacts.put(objectId, detection);
                if (previousContacts.containsKey(objectId)) {
                    maintained.add(detection);
                } else {
                    acquired.add(detection);
                }
            }
            for (Long2ObjectMap.Entry<Detection> entry : previousContacts.long2ObjectEntrySet()) {
                if (!currentContacts.containsKey(entry.getLongKey())) {
                    lost.add(entry.getValue());
                }
            }
            previousContacts.clear();
            previousContacts.putAll(currentContacts);
            currentContacts.clear();
            sender.sendMessage(new TextComponentTranslation("susy.command.warfare.probe.scan",
                    now,
                    describeDetections(detections),
                    describeDetections(acquired),
                    describeDetections(lost),
                    describeDetections(maintained)));
        }
    }
}
