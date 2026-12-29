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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import supersymmetry.api.warfare.sensors.DetectionChannel;
import supersymmetry.api.warfare.sensors.DetectionChannelRegistry;
import supersymmetry.api.warfare.sensors.DetectionSignature;
import supersymmetry.api.warfare.sensors.ITrajectoryProvider;
import supersymmetry.api.warfare.simulation.GlobalClock;
import supersymmetry.api.warfare.simulation.PlanetSimulation;
import supersymmetry.api.warfare.simulation.SimulatedObject;
import supersymmetry.common.warfare.simulations.SimulatedTestTarget;
import supersymmetry.common.warfare.simulations.Simulations;

/**
 * Admin diagnostics for warfare detection channels, simulated object signatures and test targets.
 * <p>
 * Usage: {@code /susywarfare channels | objects | testtarget spawn <channel> <signature>
 * [lifetime] [vx vy vz] | testtarget clear}.
 */
public class CommandWarfare extends CommandBase {

    private static final long DEFAULT_TEST_TARGET_LIFETIME = 200L;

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
            return getListOfStringsMatchingLastWord(args, "channels", "objects", "testtarget");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("testtarget")) {
            return getListOfStringsMatchingLastWord(args, "spawn", "clear");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("testtarget") &&
                args[1].equalsIgnoreCase("spawn")) {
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
            case "testtarget":
                handleTestTarget(sender, args);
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

    private static String formatPosition(Vec3d position) {
        return String.format(Locale.ROOT, "(%.2f, %.2f, %.2f)",
                position.x, position.y, position.z);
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
}
