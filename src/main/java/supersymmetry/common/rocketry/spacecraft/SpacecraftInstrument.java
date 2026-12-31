package supersymmetry.common.rocketry.spacecraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

import org.jetbrains.annotations.Nullable;

import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.common.blocks.rocketry.BlockSpacecraftInstrument;

/**
 * A single instrument aboard a {@link Spacecraft}, with its own state. Instruments without a registered factory use
 * this class directly, which only draws or supplies the power that their block says they do.
 * <p>
 * Instruments are referred to by their index, so those that have been used up stay in the list as spent.
 */
public class SpacecraftInstrument {

    private static final Map<String, Function<String, SpacecraftInstrument>> FACTORIES = new HashMap<>();

    /** Rockets without a proper spacecraft are assumed to carry a minimal capsule with these. */
    private static final List<String> CAPSULE_INSTRUMENTS = List.of("battery", "lander");

    static {
        register("solar_panel", SolarPanelInstrument::new);
        register("fuel_cell", FuelCellInstrument::new);
        register("arm", RobotArmInstrument::new);
        register("lander", LanderInstrument::new);
        register("lander_one_way", LanderInstrument::new);
        register("earth_landing_system", LanderInstrument::new);
    }

    @FunctionalInterface
    public interface Handler {

        /**
         * @param args
         *             one for each of the action's settings
         * @return whatever the caller should be told, or null if there is nothing to say
         * @throws SpacecraftException
         *                             if this is not possible right now
         */
        @Nullable Object run(Spacecraft spacecraft, Object... args);
    }

    public enum ActionKind {
        /** Only reads something. */
        QUERY,
        /** Turns the instrument on or off. */
        TOGGLE,
        /** Uses up the instrument. */
        SINGLE_USE
    }

    /**
     * Something that an instrument can be told to do, no matter whether by a program, a GUI, a command or a computer.
     */
    public record Action(ActionKind kind, List<ActionSetting> settings, Handler handler) {}

    private final String name;
    private final BlockSpacecraftInstrument.@Nullable Type type;
    private final Map<String, Action> actions = new LinkedHashMap<>();
    private boolean enabled = true;
    private boolean spent = false;

    protected SpacecraftInstrument(String name) {
        this.name = name;
        this.type = BlockSpacecraftInstrument.Type.getInstrument(name);
        addAction("enable", ActionKind.TOGGLE, (spacecraft, args) -> {
            this.enabled = true;
            return null;
        });
        addAction("disable", ActionKind.TOGGLE, (spacecraft, args) -> {
            this.enabled = false;
            return null;
        });
        addAction("isEnabled", ActionKind.QUERY, (spacecraft, args) -> this.enabled);
        addAction("isSpent", ActionKind.QUERY, (spacecraft, args) -> this.spent);
        addAction("isBusy", ActionKind.QUERY, (spacecraft, args) -> isBusy());
    }

    /**
     * @param name
     *             the name of the {@link BlockSpacecraftInstrument.Type}, as used in blueprints
     */
    public static void register(String name, Function<String, SpacecraftInstrument> factory) {
        FACTORIES.put(name, factory);
    }

    public static SpacecraftInstrument create(String name) {
        return FACTORIES.getOrDefault(name, SpacecraftInstrument::new).apply(name);
    }

    public static SpacecraftInstrument fromNBT(NBTTagCompound tag) {
        SpacecraftInstrument instrument = create(tag.getString("name"));
        instrument.readFromNBT(tag);
        return instrument;
    }

    /**
     * Turns the instrument counts of a blueprint into the numbered list that its spacecraft will have. This has to give
     * the same order every time, since programs are written before the spacecraft exists.
     */
    public static List<String> listNames(AbstractRocketBlueprint blueprint) {
        if (blueprint.getSpacecrafts().isEmpty()) {
            return CAPSULE_INSTRUMENTS;
        }
        List<String> names = new ArrayList<>();
        new TreeMap<>(blueprint.getInstruments())
                .forEach((name, count) -> names.addAll(Collections.nCopies(count, name)));
        return names;
    }

    /**
     * @return what to call an instrument, which includes a number if there are several of its kind
     */
    public static ITextComponent getDisplayName(List<String> names, int index) {
        if (index < 0 || index >= names.size()) {
            return new TextComponentTranslation("susy.spacecraft.instrument.unknown");
        }
        String name = names.get(index);
        ITextComponent text = new TextComponentTranslation("susy.spacecraft.instrument." + name);
        if (Collections.frequency(names, name) == 1) {
            return text;
        }
        return new TextComponentTranslation("susy.spacecraft.instrument.numbered", text,
                Collections.frequency(names.subList(0, index + 1), name));
    }

    protected final void addAction(String actionName, ActionKind kind, Handler handler, ActionSetting... settings) {
        this.actions.put(actionName, new Action(kind, List.of(settings), handler));
    }

    public Map<String, Action> getActions() {
        return Collections.unmodifiableMap(this.actions);
    }

    /**
     * @return the names of all actions that actually do something, which are those that make sense in a program
     */
    public List<String> getCommands() {
        return this.actions.entrySet().stream().filter(entry -> entry.getValue().kind() != ActionKind.QUERY)
                .map(Map.Entry::getKey).collect(Collectors.toList());
    }

    /**
     * Does not check anything about the spacecraft itself, see {@link Spacecraft#runAction}.
     */
    @Nullable Object run(Spacecraft spacecraft, String actionName, Object... args) {
        Action action = this.actions.get(actionName);
        if (action == null) {
            throw new SpacecraftException("no_action", actionName);
        }
        if (action.kind() != ActionKind.QUERY && this.spent) {
            throw new SpacecraftException("spent");
        }
        if (action.kind() == ActionKind.SINGLE_USE && !this.enabled) {
            throw new SpacecraftException("disabled");
        }
        Object[] parsed = new Object[action.settings().size()];
        for (int i = 0; i < parsed.length; i++) {
            parsed[i] = action.settings().get(i).parse(i < args.length ? args[i] : null);
        }
        return action.handler().run(spacecraft, parsed);
    }

    public String getName() {
        return this.name;
    }

    public boolean isEnabled() {
        return this.enabled;
    }

    /**
     * @return whether the instrument has been used up, and is no longer aboard
     */
    public boolean isSpent() {
        return this.spent;
    }

    /**
     * Removes this instrument from the spacecraft for good.
     */
    protected final void spend(Spacecraft spacecraft) {
        this.spent = true;
        spacecraft.removeMass(this.type == null ? 0 : BlockSpacecraftInstrument.getTypeMass(this.type));
    }

    /**
     * @return whether the instrument is still working on something that a program may wait for
     */
    public boolean isBusy() {
        return false;
    }

    /**
     * @return whether {@link #isBusy} could ever be true, so that it makes sense to wait for this
     */
    public boolean canBeBusy() {
        return false;
    }

    /**
     * Called while a program waits for this instrument.
     *
     * @throws SpacecraftException
     *                             if it cannot finish by itself
     */
    protected void checkProgress(Spacecraft spacecraft) {
        if (isBusy() && !this.enabled) {
            throw new SpacecraftException("disabled");
        }
    }

    /**
     * Called once per update while the instrument is enabled, before {@link #update}.
     *
     * @return the power supplied over this update, in watts
     */
    protected double producePower(Spacecraft spacecraft, double seconds) {
        return BlockSpacecraftInstrument.getPowerProduced(this.type);
    }

    /**
     * @return the power drawn while the instrument is enabled, in watts
     */
    public double getPowerConsumed() {
        return BlockSpacecraftInstrument.getPowerConsumed(this.type);
    }

    /**
     * Called once per update, but only while the instrument is enabled and has power.
     */
    protected void update(Spacecraft spacecraft, double seconds) {}

    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("name", this.name);
        tag.setBoolean("enabled", this.enabled);
        tag.setBoolean("spent", this.spent);
        return tag;
    }

    protected void readFromNBT(NBTTagCompound tag) {
        this.enabled = tag.getBoolean("enabled");
        this.spent = tag.getBoolean("spent");
    }
}
