package supersymmetry.common.command;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.api.space.Orbit;
import supersymmetry.api.space.Planetoid;
import supersymmetry.api.space.dimension.WorldProviderSpace;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.rocketry.RocketConfiguration;
import supersymmetry.common.rocketry.spacecraft.Spacecraft;
import supersymmetry.common.rocketry.spacecraft.SpacecraftException;
import supersymmetry.common.rocketry.spacecraft.SpacecraftInstrument;
import supersymmetry.common.rocketry.spacecraft.SpacecraftProgram;
import supersymmetry.common.rocketry.spacecraft.SpacecraftRegistry;
import supersymmetry.common.warfare.ownership.OwnershipCapture;

/**
 * Inspects and controls saved spacecraft, and creates them without having to launch anything.
 */
public class CommandSpacecraft extends CommandBase {

    @Override
    public String getName() {
        return "susyspacecraft";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "susy.command.spacecraft.usage";
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
                                          @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "list", "create", "info", "action", "program",
                    "remove");
        }
        if (args.length == 2 && Arrays.asList("info", "action", "program", "remove").contains(args[0])) {
            return getListOfStringsMatchingLastWord(args, SpacecraftRegistry.get(server).getAll().stream()
                    .map(CommandSpacecraft::shortId).collect(Collectors.toList()));
        }
        if (args.length == 3 && args[0].equals("program")) {
            return getListOfStringsMatchingLastWord(args, "pause", "resume", "skip", "clear");
        }
        return Collections.emptyList();
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length == 0) {
            throw new WrongUsageException(getUsage(sender));
        }
        SpacecraftRegistry registry = SpacecraftRegistry.get(server);
        switch (args[0]) {
            case "list" -> {
                reply(sender, "list", registry.getAll().size());
                for (Spacecraft craft : registry.getAll()) {
                    reply(sender, "list.entry", shortId(craft), craft.getName(), bodyName(craft));
                }
            }
            case "create" -> create(registry, sender, args);
            case "info" -> info(sender, find(registry, sender, args));
            case "action" -> action(registry, sender, args);
            case "program" -> program(registry, sender, args);
            case "remove" -> {
                Spacecraft craft = find(registry, sender, args);
                registry.remove(craft.getId());
                reply(sender, "removed", craft.getName());
            }
            default -> throw new WrongUsageException(getUsage(sender));
        }
    }

    /**
     * Puts the spacecraft of the held blueprint into orbit around the current body, with the program of the configurer
     * in the other hand if there is one.
     */
    private void create(SpacecraftRegistry registry, ICommandSender sender, String[] args) throws CommandException {
        EntityPlayer player = getCommandSenderAsPlayer(sender);
        AbstractRocketBlueprint blueprint = AbstractRocketBlueprint.fromItem(player.getHeldItemMainhand());
        if (blueprint == null) {
            throw new CommandException("susy.command.spacecraft.no_blueprint");
        }
        Planetoid body = Planetoid.fromDimension(player.dimension);
        Integer orbitDimension = body == null ? null : WorldProviderSpace.getOrbitDimension(body.getDimension());
        if (orbitDimension == null) {
            throw new CommandException("susy.command.spacecraft.no_orbit");
        }
        Orbit orbit = WorldProviderSpace.get(orbitDimension).orbit
                .withMeanAnomaly(player.getRNG().nextDouble() * 2 * Math.PI);
        String name = args.length > 1 ? buildString(args, 1) : blueprint.getName();
        Spacecraft craft = Spacecraft.fromBlueprint(blueprint, name, OwnershipCapture.captureForPlayer(player), body,
                orbit);
        ItemStack configurer = player.getHeldItemOffhand();
        if (configurer.isItemEqual(SuSyMetaItems.ROCKET_CONFIGURER.getStackForm()) && configurer.hasTagCompound()) {
            RocketConfiguration configuration = RocketConfiguration.fromNBT(configurer.getTagCompound());
            if (!configuration.getInstruments().equals(craft.getInstrumentNames())) {
                throw new CommandException("susy.command.spacecraft.wrong_program");
            }
            craft.setProgram(configuration.getProgram());
        }
        registry.add(craft);
        reply(sender, "created", craft.getName(), shortId(craft));
    }

    private void info(ICommandSender sender, Spacecraft craft) {
        reply(sender, "info.header", craft.getName(), craft.getId(), bodyName(craft), craft.getOwnership());
        reply(sender, "info.energy", kilowattHours(craft.getEnergy()), kilowattHours(craft.getEnergyCapacity()),
                craft.isSunlit(), craft.isDormant());
        reply(sender, "info.status", Math.round(craft.getTemperature()), Math.round(craft.getPropellant()),
                Math.round(craft.getPropellantCapacity()));
        reply(sender, "info.crew", craft.getCrew().size(), craft.hasLifeSupport(), craft.isLifeSupportActive(),
                craft.getCargo().getCurrentVolume(), craft.getCargo().getMaxVolume());
        for (int i = 0; i < craft.getInstruments().size(); i++) {
            SpacecraftInstrument instrument = craft.getInstruments().get(i);
            reply(sender, "info.instrument", i, instrument.getName(), instrument.isEnabled(), instrument.isSpent(),
                    String.join(", ", instrument.getActions().keySet()));
        }
        SpacecraftProgram program = craft.getProgram();
        reply(sender, "info.program", program.getSteps().size(), program.isPaused());
        for (int i = 0; i < program.getSteps().size(); i++) {
            reply(sender, i == program.getCurrent() ? "info.current_step" : "info.step", i + 1,
                    program.getSteps().get(i).describe(craft.getInstrumentNames()));
        }
        if (program.getFault() != null) {
            sender.sendMessage(program.getFault());
        }
    }

    private void program(SpacecraftRegistry registry, ICommandSender sender, String[] args) throws CommandException {
        SpacecraftProgram program = find(registry, sender, args).getProgram();
        switch (args.length < 3 ? "" : args[2]) {
            case "pause" -> program.pause();
            case "resume" -> program.resume();
            case "skip" -> program.skip();
            case "clear" -> program.clear();
            default -> throw new WrongUsageException(getUsage(sender));
        }
        registry.markDirty();
        reply(sender, "action", "ok");
    }

    private void action(SpacecraftRegistry registry, ICommandSender sender, String[] args) throws CommandException {
        Spacecraft craft = find(registry, sender, args);
        if (args.length < 4) {
            throw new WrongUsageException(getUsage(sender));
        }
        try {
            Object result = craft.runAction(parseInt(args[2]), args[3],
                    (Object[]) Arrays.copyOfRange(args, 4, args.length));
            registry.markDirty();
            reply(sender, "action", String.valueOf(result == null ? "ok" : result));
        } catch (SpacecraftException e) {
            throw new CommandException("susy.command.spacecraft.action_failed", e.getText());
        }
    }

    private Spacecraft find(SpacecraftRegistry registry, ICommandSender sender, String[] args) throws CommandException {
        if (args.length < 2) {
            throw new WrongUsageException(getUsage(sender));
        }
        List<Spacecraft> matches = registry.getAll().stream()
                .filter(craft -> craft.getId().toString().startsWith(args[1])).collect(Collectors.toList());
        if (matches.size() != 1) {
            throw new CommandException("susy.command.spacecraft.not_found", args[1]);
        }
        return matches.get(0);
    }

    private static String shortId(Spacecraft craft) {
        return craft.getId().toString().substring(0, 8);
    }

    private static Object bodyName(Spacecraft craft) {
        Planetoid body = craft.getBody();
        return body == null ? "?" : new TextComponentTranslation(body.getTranslationKey());
    }

    private static String kilowattHours(double joules) {
        return String.format("%.2f", joules / 3.6e6);
    }

    private static void reply(ICommandSender sender, String key, Object... args) {
        sender.sendMessage(new TextComponentTranslation("susy.command.spacecraft." + key, args));
    }
}
