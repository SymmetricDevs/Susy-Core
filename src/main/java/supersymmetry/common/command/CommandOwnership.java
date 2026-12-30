package supersymmetry.common.command;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.TextComponentTranslation;

import org.jspecify.annotations.Nullable;

import com.feed_the_beast.ftblib.lib.data.ForgeTeam;
import com.feed_the_beast.ftblib.lib.data.Universe;
import com.feed_the_beast.ftblib.lib.math.ChunkDimPos;
import com.feed_the_beast.ftbutilities.data.ClaimedChunks;

import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import supersymmetry.api.warfare.ownership.IOwned;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.api.warfare.simulation.PlanetSimulation;
import supersymmetry.api.warfare.simulation.SimulatedObject;
import supersymmetry.common.faction.FactionHateManager;
import supersymmetry.common.warfare.ownership.TeamIdentityData;
import supersymmetry.common.warfare.simulations.Simulations;

/**
 * Diagnostic command used to verify team identity persistence and ownership capture lookups.
 *
 * <p>
 * Usage: {@code /susyownership inspect <team|player|chunk> [args]}.
 */
public class CommandOwnership extends CommandBase {

    @Override
    public String getName() {
        return "susyownership";
    }

    @Override
    public String getUsage(ICommandSender sender) {
        return "susy.command.ownership.usage";
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
                                          @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(args, "inspect", "list");
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("inspect")) {
            return getListOfStringsMatchingLastWord(args, "team", "player", "chunk", "block");
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("inspect")) {
            if (args[1].equalsIgnoreCase("team")) {
                Universe universe = Universe.get();
                if (universe != null) {
                    List<String> teamIds = new ArrayList<>();
                    for (ForgeTeam team : universe.getTeams()) {
                        if (team != null && team.isValid()) {
                            teamIds.add(team.getId());
                        }
                    }
                    return getListOfStringsMatchingLastWord(args, teamIds);
                }
            } else if (args[1].equalsIgnoreCase("player")) {
                return getListOfStringsMatchingLastWord(args, server.getPlayerList().getOnlinePlayerNames());
            }
        }
        return Collections.emptyList();
    }

    @Override
    public void execute(MinecraftServer server, ICommandSender sender, String[] args) throws CommandException {
        if (args.length >= 1 && args[0].equalsIgnoreCase("list")) {
            listSimulationObjects(sender);
            return;
        }
        if (args.length < 2 || !args[0].equalsIgnoreCase("inspect")) {
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.usage"));
            return;
        }

        String target = args[1].toLowerCase(Locale.ROOT);
        switch (target) {
            case "team":
                inspectTeam(sender, args);
                break;
            case "player":
                inspectPlayer(server, sender, args);
                break;
            case "chunk":
                inspectChunk(sender, args);
                break;
            case "block":
                inspectBlock(sender);
                break;
            default:
                sender.sendMessage(new TextComponentTranslation("susy.command.ownership.invalid", target));
                break;
        }
    }

    /**
     * Shows a team's durable ownership UUID and whether it resolves back to the team.
     */
    private static void inspectTeam(ICommandSender sender, String[] args) throws CommandException {
        ForgeTeam team;
        if (args.length >= 3) {
            Universe universe = Universe.get();
            team = universe == null ? null : universe.getTeam(args[2]);
            if (team == null || !team.isValid()) {
                sender.sendMessage(new TextComponentTranslation("susy.command.ownership.team.missing", args[2]));
                return;
            }
        } else {
            EntityPlayer player = getCommandSenderAsPlayer(sender);
            team = FactionHateManager.getTeam(player);
            if (team == null) {
                sender.sendMessage(
                        new TextComponentTranslation("susy.command.ownership.team.missing", player.getName()));
                return;
            }
        }

        TeamIdentityData data = TeamIdentityData.get(team);
        if (data == null) {
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.identity_missing", team.getId()));
            return;
        }

        UUID teamUuid = data.getOrCreateTeamId();
        ForgeTeam resolved = TeamIdentityData.findTeamByUuid(teamUuid);
        sender.sendMessage(
                new TextComponentTranslation("susy.command.ownership.team.header", team.getId(), team.getUID()));
        sender.sendMessage(new TextComponentTranslation("susy.command.ownership.team.uuid", teamUuid.toString()));
        sender.sendMessage(new TextComponentTranslation("susy.command.ownership.team.resolves",
                resolved == null ? "none" : resolved.getId()));
    }

    /**
     * Shows the player's current FTB team and the ownership that capture would produce.
     */
    private static void inspectPlayer(MinecraftServer server, ICommandSender sender, String[] args)
                                                                                                    throws CommandException {
        EntityPlayer player = args.length >= 3 ? getPlayer(server, sender, args[2]) : getCommandSenderAsPlayer(sender);
        UUID playerId = player.getGameProfile().getId();
        sender.sendMessage(new TextComponentTranslation("susy.command.ownership.player.header", player.getName(),
                playerId.toString()));

        ForgeTeam team = FactionHateManager.getTeam(player);
        if (team == null) {
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.player.team_none"));
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.player.captured",
                    Ownership.player(playerId).toString()));
            return;
        }

        sender.sendMessage(new TextComponentTranslation("susy.command.ownership.player.team", team.getId()));
        TeamIdentityData data = TeamIdentityData.get(team);
        if (data == null) {
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.identity_missing", team.getId()));
            return;
        }

        UUID teamUuid = data.getOrCreateTeamId();
        sender.sendMessage(
                new TextComponentTranslation("susy.command.ownership.player.team_uuid", teamUuid.toString()));
        sender.sendMessage(new TextComponentTranslation("susy.command.ownership.player.captured",
                Ownership.team(teamUuid, playerId).toString()));
    }

    /**
     * Shows the chunk claim status and, when claimed, the claiming team and its durable UUID.
     */
    private static void inspectChunk(ICommandSender sender, String[] args) throws CommandException {
        int dim;
        BlockPos pos;
        if (args.length >= 5) {
            pos = new BlockPos(parseInt(args[2]), 0, parseInt(args[3]));
            dim = parseInt(args[4]);
        } else if (args.length == 4) {
            pos = new BlockPos(parseInt(args[2]), 0, parseInt(args[3]));
            dim = sender.getEntityWorld().provider.getDimension();
        } else {
            pos = sender.getPosition();
            dim = sender.getEntityWorld().provider.getDimension();
        }

        ChunkDimPos chunk = new ChunkDimPos(pos, dim);
        sender.sendMessage(new TextComponentTranslation("susy.command.ownership.chunk.header", chunk.posX, chunk.posZ,
                chunk.dim));

        if (!ClaimedChunks.isActive()) {
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.chunk.inactive"));
            return;
        }

        ForgeTeam team = ClaimedChunks.instance.getChunkTeam(chunk);
        if (team == null || !team.isValid()) {
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.chunk.unclaimed"));
            return;
        }

        sender.sendMessage(new TextComponentTranslation("susy.command.ownership.chunk.team", team.getId()));
        TeamIdentityData data = TeamIdentityData.get(team);
        if (data == null) {
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.identity_missing", team.getId()));
            return;
        }
        sender.sendMessage(new TextComponentTranslation("susy.command.ownership.chunk.team_uuid",
                data.getOrCreateTeamId().toString()));
    }

    /**
     * Shows the ownership of the block the player is looking at when it is an owned machine.
     */
    private static void inspectBlock(ICommandSender sender) throws CommandException {
        EntityPlayer player = getCommandSenderAsPlayer(sender);
        Vec3d eyePos = player.getPositionEyes(1.0F);
        Vec3d lookEnd = eyePos.add(player.getLookVec().scale(16.0D));
        RayTraceResult hit = player.world.rayTraceBlocks(eyePos, lookEnd, false, true, false);
        if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) {
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.block.no_target"));
            return;
        }

        BlockPos pos = hit.getBlockPos();
        TileEntity tileEntity = player.world.getTileEntity(pos);
        if (tileEntity instanceof IGregTechTileEntity holder) {
            MetaTileEntity metaTileEntity = holder.getMetaTileEntity();
            if (metaTileEntity instanceof IOwned owned) {
                sender.sendMessage(new TextComponentTranslation("susy.command.ownership.block.owned",
                        metaTileEntity.getStackForm().getDisplayName(), pos.getX(), pos.getY(), pos.getZ(),
                        owned.getOwnership().toString()));
                return;
            }
        }
        sender.sendMessage(new TextComponentTranslation("susy.command.ownership.block.not_owned",
                pos.getX(), pos.getY(), pos.getZ()));
    }

    /**
     * Lists every loaded simulation object with its stored ownership and team resolution result.
     */
    private static void listSimulationObjects(ICommandSender sender) {
        Collection<PlanetSimulation> loaded = Simulations.getLoadedSimulations();
        if (loaded.isEmpty()) {
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.list.empty"));
            return;
        }

        List<PlanetSimulation> simulations = new ArrayList<>(loaded);
        simulations.sort(Comparator.comparingInt(simulation -> simulation.getWorld() == null ?
                Integer.MAX_VALUE : simulation.getWorld().provider.getDimension()));
        for (PlanetSimulation simulation : simulations) {
            int dimension = simulation.getWorld() == null ? -1 :
                    simulation.getWorld().provider.getDimension();
            Collection<SimulatedObject> objects = simulation.getObjects();
            sender.sendMessage(new TextComponentTranslation("susy.command.ownership.list.simulation",
                    dimension, objects.size()));

            List<SimulatedObject> sortedObjects = new ArrayList<>(objects);
            sortedObjects.sort(Comparator.comparingLong(SimulatedObject::getID));
            for (SimulatedObject object : sortedObjects) {
                sender.sendMessage(new TextComponentTranslation("susy.command.ownership.list.object",
                        object.getID(), object.getType(), describeOwnership(object.getOwnership())));
            }
        }
    }

    private static String describeOwnership(Ownership ownership) {
        if (ownership.getKind() == Ownership.Kind.TEAM) {
            ForgeTeam team = TeamIdentityData.findTeamByUuid(ownership.getTeamId());
            return ownership + " (resolved: " + (team == null ? "UNKNOWN" : "team " + team.getId()) + ")";
        }
        return ownership.toString();
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }
}
