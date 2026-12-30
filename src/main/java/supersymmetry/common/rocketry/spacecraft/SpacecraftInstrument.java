package supersymmetry.common.rocketry.spacecraft;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.nbt.NBTTagCompound;

import org.jetbrains.annotations.Nullable;

import supersymmetry.common.blocks.rocketry.BlockSpacecraftInstrument;

/**
 * A single instrument aboard a {@link Spacecraft}, with its own state. Instruments without a registered factory use
 * this class directly, which only draws or supplies the power that their block says they do.
 */
public class SpacecraftInstrument {

    private static final Map<String, Function<String, SpacecraftInstrument>> FACTORIES = new HashMap<>();

    static {
        register("solar_panel", SolarPanelInstrument::new);
        register("fuel_cell", FuelCellInstrument::new);
    }

    /**
     * Something that an instrument can be told to do, no matter whether by a GUI, a command or a computer.
     */
    @FunctionalInterface
    public interface Action {

        /**
         * @return whatever the caller should be told, or null if there is nothing to say
         * @throws IllegalArgumentException
         *                                  if the arguments make no sense, with a message for the caller
         */
        @Nullable Object run(Spacecraft spacecraft, Object... args);
    }

    private final String name;
    private final BlockSpacecraftInstrument.@Nullable Type type;
    private final Map<String, Action> actions = new LinkedHashMap<>();
    private boolean enabled = true;

    protected SpacecraftInstrument(String name) {
        this.name = name;
        this.type = BlockSpacecraftInstrument.Type.getInstrument(name);
        addAction("enable", (spacecraft, args) -> {
            this.enabled = true;
            return null;
        });
        addAction("disable", (spacecraft, args) -> {
            this.enabled = false;
            return null;
        });
        addAction("isEnabled", (spacecraft, args) -> this.enabled);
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

    protected final void addAction(String actionName, Action action) {
        this.actions.put(actionName, action);
    }

    public Map<String, Action> getActions() {
        return Collections.unmodifiableMap(this.actions);
    }

    public String getName() {
        return this.name;
    }

    public boolean isEnabled() {
        return this.enabled;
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
        return tag;
    }

    protected void readFromNBT(NBTTagCompound tag) {
        this.enabled = tag.getBoolean("enabled");
    }
}
