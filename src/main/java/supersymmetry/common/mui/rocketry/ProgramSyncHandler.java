package supersymmetry.common.mui.rocketry;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.text.ITextComponent;
import net.minecraftforge.common.util.Constants;

import org.jetbrains.annotations.Nullable;

import com.cleanroommc.modularui.value.sync.SyncHandler;

import supersymmetry.common.rocketry.spacecraft.ProgramStep;
import supersymmetry.common.rocketry.spacecraft.Spacecraft;
import supersymmetry.common.rocketry.spacecraft.SpacecraftException;
import supersymmetry.common.rocketry.spacecraft.SpacecraftInstrument;
import supersymmetry.common.rocketry.spacecraft.SpacecraftProgram;

/**
 * Shows a {@link SpacecraftProgram} to the client, and lets it make changes.
 */
public class ProgramSyncHandler extends SyncHandler {

    /**
     * Where a program is stored. Only exists on the server.
     */
    public interface Target {

        List<String> getInstruments();

        SpacecraftProgram getProgram();

        /**
         * @return the indices of the instruments that have already been used up
         */
        default Set<Integer> getSpentInstruments() {
            return Collections.emptySet();
        }

        /**
         * @return the surface dimension of the body that the spacecraft currently orbits, or null if it does not exist
         *         yet
         */
        default @Nullable Integer getDimension() {
            return null;
        }

        default int getTravelBudget() {
            return Spacecraft.DEFAULT_TRAVEL_BUDGET;
        }

        default @Nullable ITextComponent getStatus() {
            return null;
        }

        default void onEdited(EntityPlayer player) {}

        /**
         * Runs an action right now, by hand.
         */
        default void runAction(int instrument, String action, Object[] args) {
            throw new SpacecraftException("not_flying");
        }
    }

    public enum Edit {
        INSERT,
        SET,
        REMOVE,
        SWAP_WITH_NEXT,
        CLEAR,
        PAUSE,
        RESUME,
        SKIP,
        /** Runs the step right now, without changing the program. */
        RUN
    }

    private static final int SYNC_PROGRAM = 0;

    private final @Nullable Target target;
    private NBTTagCompound lastSent = new NBTTagCompound();

    // What the client knows
    private List<String> instruments = Collections.emptyList();
    private Set<Integer> spent = Collections.emptySet();
    private SpacecraftProgram program = new SpacecraftProgram();
    private Map<Integer, ITextComponent> problems = Collections.emptyMap();
    private @Nullable Integer dimension;
    private int travelBudget;
    private @Nullable ITextComponent status;

    /**
     * @param target
     *               null on the client
     */
    public ProgramSyncHandler(@Nullable Target target) {
        this.target = target;
    }

    @Override
    public void detectAndSendChanges(boolean init) {
        if (this.target == null) {
            return;
        }
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList instrumentList = new NBTTagList();
        this.target.getInstruments().forEach(name -> instrumentList.appendTag(new NBTTagString(name)));
        tag.setTag("instruments", instrumentList);
        tag.setIntArray("spent", this.target.getSpentInstruments().stream().mapToInt(i -> i).sorted().toArray());
        tag.setTag("program", this.target.getProgram().writeToNBT());
        if (this.target.getDimension() != null) {
            tag.setInteger("dimension", this.target.getDimension());
        }
        tag.setInteger("travelBudget", this.target.getTravelBudget());
        ITextComponent currentStatus = this.target.getStatus();
        if (currentStatus != null) {
            tag.setString("status", ITextComponent.Serializer.componentToJson(currentStatus));
        }
        if (init || !tag.equals(this.lastSent)) {
            this.lastSent = tag;
            syncToClient(SYNC_PROGRAM, buf -> buf.writeCompoundTag(tag));
        }
    }

    @Override
    public void readOnClient(int id, PacketBuffer buf) throws IOException {
        NBTTagCompound tag = buf.readCompoundTag();
        if (id != SYNC_PROGRAM || tag == null) {
            return;
        }
        NBTTagList instrumentList = tag.getTagList("instruments", Constants.NBT.TAG_STRING);
        List<String> names = new ArrayList<>();
        for (int i = 0; i < instrumentList.tagCount(); i++) {
            names.add(instrumentList.getStringTagAt(i));
        }
        this.instruments = names;
        this.spent = Arrays.stream(tag.getIntArray("spent")).boxed().collect(Collectors.toSet());
        this.program = SpacecraftProgram.fromNBT(tag.getCompoundTag("program"));
        this.dimension = tag.hasKey("dimension") ? tag.getInteger("dimension") : null;
        this.travelBudget = tag.getInteger("travelBudget");
        this.status = tag.hasKey("status") ? ITextComponent.Serializer.jsonToComponent(tag.getString("status")) : null;
        findProblems();
    }

    private void findProblems() {
        this.problems = this.program.findProblems(this.instruments, this.spent, this.dimension,
                this.travelBudget);
    }

    /**
     * Called on the client. The change also shows up immediately, without waiting for the server.
     */
    public void edit(Edit edit, int index, @Nullable ProgramStep step) {
        apply(this.program, edit, index, step);
        findProblems();
        syncToServer(edit.ordinal(), buf -> {
            buf.writeVarInt(index);
            buf.writeCompoundTag(step == null ? new NBTTagCompound() : step.writeToNBT());
        });
    }

    @Override
    public void readOnServer(int id, PacketBuffer buf) throws IOException {
        int index = buf.readVarInt();
        NBTTagCompound tag = buf.readCompoundTag();
        if (this.target == null || tag == null || id < 0 || id >= Edit.values().length) {
            return;
        }
        Edit edit = Edit.values()[id];
        ProgramStep step = ProgramStep.fromNBT(tag);
        EntityPlayer player = getSyncManager().getPlayer();
        if (edit == Edit.RUN) {
            run(this.target, step, player);
            return;
        }
        apply(this.target.getProgram(), edit, index, step);
        this.target.onEdited(player);
        // The client may have guessed wrong
        this.lastSent = new NBTTagCompound();
    }

    private static void run(Target target, ProgramStep step, EntityPlayer player) {
        try {
            List<String> names = target.getInstruments();
            if (step.getType() != ProgramStep.Type.ACTION || step.getInstrument() < 0 ||
                    step.getInstrument() >= names.size()) {
                return;
            }
            SpacecraftInstrument.Action action = SpacecraftInstrument.create(names.get(step.getInstrument()))
                    .getActions().get(step.getAction());
            Object[] args = action == null ? new Object[0] :
                    action.settings().stream().map(step::getSetting).toArray();
            target.runAction(step.getInstrument(), step.getAction(), args);
        } catch (SpacecraftException e) {
            player.sendMessage(e.getText());
        }
    }

    private static void apply(SpacecraftProgram program, Edit edit, int index, @Nullable ProgramStep step) {
        switch (edit) {
            case INSERT -> program.insert(index, step);
            case SET -> program.set(index, step);
            case REMOVE -> program.remove(index);
            case SWAP_WITH_NEXT -> program.swapWithNext(index);
            case CLEAR -> program.clear();
            case PAUSE -> program.pause();
            case RESUME -> program.resume();
            case SKIP -> program.skip();
            case RUN -> {}
        }
    }

    public List<String> getInstruments() {
        return this.instruments;
    }

    public SpacecraftProgram getProgram() {
        return this.program;
    }

    public Map<Integer, ITextComponent> getProblems() {
        return this.problems;
    }

    public @Nullable ITextComponent getStatus() {
        return this.status;
    }
}
