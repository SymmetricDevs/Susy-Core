package supersymmetry.common.rocketry.spacecraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.util.Constants;

import org.jetbrains.annotations.Nullable;

import supersymmetry.api.space.Planetoid;

/**
 * What a spacecraft does, one step after another. Steps that are done stay in the list, but can no longer be changed.
 */
public class SpacecraftProgram {

    public static final int MAX_STEPS = 32;

    private final List<ProgramStep> steps = new ArrayList<>();
    private int current = 0;
    /** Spent on the current step, in seconds. */
    private double elapsed = 0;
    private boolean paused = false;
    /** Why the program had to pause by itself. */
    private @Nullable ITextComponent fault;

    /**
     * Works on the current step, and moves on to the next one if it is done.
     */
    void update(Spacecraft spacecraft, double seconds) {
        if (this.paused || isFinished()) {
            return;
        }
        ProgramStep step = this.steps.get(this.current);
        if (this.elapsed == 0 && step.getType() == ProgramStep.Type.WAIT_CONFIRMATION) {
            spacecraft.notifyPlayers(new TextComponentTranslation("susy.spacecraft.notify.confirmation"));
        }
        this.elapsed += seconds;
        try {
            if (step.run(spacecraft, this.elapsed)) {
                skip();
                if (isFinished()) {
                    spacecraft.notifyPlayers(new TextComponentTranslation("susy.spacecraft.notify.finished"));
                }
            }
        } catch (SpacecraftException e) {
            this.paused = true;
            this.fault = e.getText();
            spacecraft.notifyPlayers(
                    new TextComponentTranslation("susy.spacecraft.notify.fault", this.current + 1, e.getText()));
        }
    }

    public List<ProgramStep> getSteps() {
        return Collections.unmodifiableList(this.steps);
    }

    /**
     * @return the index of the step being worked on, which is the number of steps if the program is finished
     */
    public int getCurrent() {
        return this.current;
    }

    public boolean isFinished() {
        return this.current >= this.steps.size();
    }

    public boolean isPaused() {
        return this.paused;
    }

    public @Nullable ITextComponent getFault() {
        return this.fault;
    }

    public void pause() {
        this.paused = true;
    }

    public void resume() {
        this.paused = false;
        this.fault = null;
    }

    /**
     * Moves on to the next step, no matter whether this one is done.
     */
    public void skip() {
        if (!isFinished()) {
            this.current++;
            this.elapsed = 0;
            this.fault = null;
        }
    }

    /**
     * @return whether the step is not done yet
     */
    public boolean canEdit(int index) {
        return index >= this.current && index < this.steps.size();
    }

    /**
     * @return whether there was a place for the new step
     */
    public boolean insert(int index, ProgramStep step) {
        if (index < this.current || index > this.steps.size() || this.steps.size() >= MAX_STEPS) {
            return false;
        }
        this.steps.add(index, step);
        onEdit(index);
        return true;
    }

    public void set(int index, ProgramStep step) {
        if (canEdit(index)) {
            this.steps.set(index, step);
            onEdit(index);
        }
    }

    public void remove(int index) {
        if (canEdit(index)) {
            this.steps.remove(index);
            onEdit(index);
        }
    }

    /**
     * Swaps a step with the one after it.
     */
    public void swapWithNext(int index) {
        if (canEdit(index) && canEdit(index + 1)) {
            Collections.swap(this.steps, index, index + 1);
            onEdit(index);
        }
    }

    /**
     * Removes all steps, including those that are done.
     */
    public void clear() {
        this.steps.clear();
        this.current = 0;
        onEdit(0);
    }

    private void onEdit(int index) {
        if (index == this.current) {
            this.elapsed = 0;
            this.fault = null;
        }
    }

    /**
     * Looks for remaining steps that cannot possibly work.
     *
     * @param instruments
     *                       the names of the spacecraft's instruments
     * @param spent
     *                       the indices of the instruments that have already been used up
     * @param startDimension
     *                       where the spacecraft is at the current step. Travel is not checked if this is null.
     * @param travelBudget
     *                       see {@link #getTravelCost}
     * @return what is wrong with each of these steps, by index
     */
    public Map<Integer, ITextComponent> findProblems(List<String> instruments, Set<Integer> spent,
                                                     @Nullable Integer startDimension, int travelBudget) {
        Map<Integer, ITextComponent> problems = new TreeMap<>();
        List<SpacecraftInstrument> prototypes = instruments.stream().map(SpacecraftInstrument::create)
                .collect(Collectors.toList());
        Set<Integer> used = new HashSet<>(spent);
        Integer dimension = startDimension;
        int budget = travelBudget;
        for (int i = this.current; i < this.steps.size(); i++) {
            ProgramStep step = this.steps.get(i);
            switch (step.getType()) {
                case ACTION -> {
                    SpacecraftInstrument.Action action = step.getInstrument() < 0 ||
                            step.getInstrument() >= prototypes.size() ? null :
                                    prototypes.get(step.getInstrument()).getActions().get(step.getAction());
                    if (action == null) {
                        problems.put(i, new SpacecraftException("no_action", step.getAction()).getText());
                    } else if (used.contains(step.getInstrument())) {
                        problems.put(i, new SpacecraftException("spent").getText());
                    } else if (action.kind() == SpacecraftInstrument.ActionKind.SINGLE_USE) {
                        used.add(step.getInstrument());
                    }
                }
                case WAIT_INSTRUMENT -> {
                    if (step.getInstrument() < 0 || step.getInstrument() >= prototypes.size()) {
                        problems.put(i, new SpacecraftException("no_instrument").getText());
                    }
                }
                case TRAVEL -> {
                    if (dimension != null) {
                        budget -= getTravelCost(dimension, step.getDestination());
                        if (budget < 0) {
                            problems.put(i, new SpacecraftException("too_far").getText());
                        }
                        dimension = step.getDestination();
                    }
                }
                default -> {}
            }
        }
        return problems;
    }

    /**
     * @return how much of a spacecraft's travel budget it takes to go between two bodies: 1 within a planetary system,
     *         and 3 within a star system
     */
    // TODO: replace the budget with the actual amount of propellant
    public static int getTravelCost(int fromDimension, int toDimension) {
        if (fromDimension == toDimension) {
            return 0;
        }
        Planetoid from = getPlanetarySystem(fromDimension);
        Planetoid to = getPlanetarySystem(toDimension);
        if (from == null || to == null) {
            return 10;
        }
        if (from == to) {
            return 1;
        }
        return from.getStarSystem() == to.getStarSystem() ? 3 : 8;
    }

    private static @Nullable Planetoid getPlanetarySystem(int dimension) {
        Planetoid body = Planetoid.fromDimension(dimension);
        return body == null ? null : body.getPlanetarySystem();
    }

    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList list = new NBTTagList();
        for (ProgramStep step : this.steps) {
            list.appendTag(step.writeToNBT());
        }
        tag.setTag("steps", list);
        tag.setInteger("current", this.current);
        tag.setDouble("elapsed", this.elapsed);
        tag.setBoolean("paused", this.paused);
        if (this.fault != null) {
            tag.setString("fault", ITextComponent.Serializer.componentToJson(this.fault));
        }
        return tag;
    }

    public static SpacecraftProgram fromNBT(NBTTagCompound tag) {
        SpacecraftProgram program = new SpacecraftProgram();
        NBTTagList list = tag.getTagList("steps", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < Math.min(list.tagCount(), MAX_STEPS); i++) {
            program.steps.add(ProgramStep.fromNBT(list.getCompoundTagAt(i)));
        }
        program.current = Math.max(0, Math.min(tag.getInteger("current"), program.steps.size()));
        program.elapsed = tag.getDouble("elapsed");
        program.paused = tag.getBoolean("paused");
        if (tag.hasKey("fault")) {
            program.fault = ITextComponent.Serializer.jsonToComponent(tag.getString("fault"));
        }
        return program;
    }
}
