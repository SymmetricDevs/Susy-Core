package supersymmetry.common.command;

import java.util.Collections;
import java.util.List;

import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.WrongUsageException;
import net.minecraft.entity.Entity;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.math.BlockPos;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import supersymmetry.common.entities.humanoid.EntityHumanoid;
import supersymmetry.common.entities.humanoid.HumanoidActionDefinition;
import supersymmetry.common.entities.humanoid.HumanoidActions;

/**
 * Test and debug command for starting authored humanoid actions on nearby humanoid entities.
 */
public class CommandHumanoidAction extends CommandBase {

    /** Default entity selector used when no target selector is supplied. */
    private static final String DEFAULT_SELECTOR = "@e[type=susy:humanoid,r=10,limit=1]";

    @NotNull @Override
    public String getName() {
        return "humanoidaction";
    }

    @NotNull @Override
    public String getUsage(@NotNull ICommandSender sender) {
        return "susy.command.humanoid.action.usage";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 2;
    }

    @Override
    public List<String> getTabCompletions(MinecraftServer server, ICommandSender sender, String[] args,
                                          @Nullable BlockPos targetPos) {
        if (args.length == 1) {
            String[] ids = new String[HumanoidActions.getAll().size()];
            for (int i = 0; i < ids.length; i++) {
                ids[i] = HumanoidActions.getAll().get(i).getId();
            }
            return getListOfStringsMatchingLastWord(args, ids);
        }
        if (args.length == 2) {
            return Collections.emptyList();
        }
        return super.getTabCompletions(server, sender, args, targetPos);
    }

    @Override
    public void execute(@NotNull MinecraftServer server, @NotNull ICommandSender sender, String[] args)
                                                                                                        throws CommandException {
        if (args.length < 1) {
            throw new WrongUsageException(this.getUsage(sender));
        }
        HumanoidActionDefinition action = HumanoidActions.get(args[0]);
        if (action == null) {
            throw new CommandException("susy.command.humanoid.action.unknown", args[0]);
        }
        String selector = args.length > 1 ? args[1] : DEFAULT_SELECTOR;
        List<Entity> targets = CommandBase.getEntityList(server, sender, selector);
        int started = 0;
        for (Entity target : targets) {
            if (target instanceof EntityHumanoid && ((EntityHumanoid) target).startAction(action)) {
                started++;
            }
        }
        if (started == 0) {
            throw new CommandException("susy.command.humanoid.action.none");
        }
        notifyCommandListener(sender, this, "susy.command.humanoid.action.success", action.getId(), started);
    }
}
