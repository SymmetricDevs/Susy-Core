package supersymmetry.common.rocketry.spacecraft;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;

import supersymmetry.api.space.Planetoid;

/**
 * One step of a {@link SpacecraftProgram}. Immutable.
 */
public final class ProgramStep {

    public enum Type {
        /** Runs an instrument's action, which may well take longer than the step itself. */
        ACTION,
        /** Travels to the orbit of another body. */
        TRAVEL,
        /** Waits for a fixed time. */
        WAIT_TIME,
        /** Waits until an instrument is done with whatever it is doing. */
        WAIT_INSTRUMENT,
        /** Waits until the batteries are charged. */
        WAIT_CHARGE,
        /** Waits until somebody tells the program to continue. */
        WAIT_CONFIRMATION,
        /** Destroys the spacecraft, so that it does not remain in orbit forever. */
        DEORBIT
    }

    private final Type type;
    private final NBTTagCompound data;

    private ProgramStep(Type type, NBTTagCompound data) {
        this.type = type;
        this.data = data;
    }

    public static ProgramStep create(Type type) {
        NBTTagCompound data = new NBTTagCompound();
        switch (type) {
            case ACTION -> data.setString("action", "enable");
            case WAIT_TIME -> data.setInteger("seconds", 60);
            case WAIT_CHARGE -> data.setInteger("percent", 100);
            default -> {}
        }
        return new ProgramStep(type, data);
    }

    public static ProgramStep action(int instrument, String action) {
        return create(Type.ACTION).withInstrument(instrument).withAction(action);
    }

    public Type getType() {
        return this.type;
    }

    public int getInstrument() {
        return this.data.getInteger("instrument");
    }

    public ProgramStep withInstrument(int instrument) {
        return with(tag -> tag.setInteger("instrument", instrument));
    }

    public String getAction() {
        return this.data.getString("action");
    }

    public ProgramStep withAction(String action) {
        return with(tag -> tag.setString("action", action));
    }

    public Object getSetting(ActionSetting setting) {
        return setting.read(this.data.getCompoundTag("settings"));
    }

    public ProgramStep withSetting(ActionSetting setting, Object value) {
        return with(tag -> {
            NBTTagCompound settings = tag.getCompoundTag("settings");
            setting.write(settings, value);
            tag.setTag("settings", settings);
        });
    }

    /** The surface dimension of the body to travel to. */
    public int getDestination() {
        return this.data.getInteger("destination");
    }

    public ProgramStep withDestination(int dimension) {
        return with(tag -> tag.setInteger("destination", dimension));
    }

    public int getSeconds() {
        return this.data.getInteger("seconds");
    }

    public ProgramStep withSeconds(int seconds) {
        return with(tag -> tag.setInteger("seconds", seconds));
    }

    public int getPercent() {
        return this.data.getInteger("percent");
    }

    public ProgramStep withPercent(int percent) {
        return with(tag -> tag.setInteger("percent", percent));
    }

    private ProgramStep with(Consumer<NBTTagCompound> change) {
        NBTTagCompound copy = this.data.copy();
        change.accept(copy);
        return new ProgramStep(this.type, copy);
    }

    /**
     * @param elapsed
     *                how long this step has been running, in seconds
     * @return whether the step is done
     * @throws SpacecraftException
     *                             if it cannot be done
     */
    boolean run(Spacecraft spacecraft, double elapsed) {
        switch (this.type) {
            case ACTION -> {
                spacecraft.runStep(this);
                return true;
            }
            case TRAVEL -> {
                return spacecraft.travel(getDestination(), elapsed);
            }
            case WAIT_TIME -> {
                return elapsed >= getSeconds();
            }
            case WAIT_INSTRUMENT -> {
                SpacecraftInstrument instrument = spacecraft.getInstrument(getInstrument());
                instrument.checkProgress(spacecraft);
                return !instrument.isBusy();
            }
            case WAIT_CHARGE -> {
                return spacecraft.getEnergy() * 100 >= spacecraft.getEnergyCapacity() * getPercent();
            }
            case WAIT_CONFIRMATION -> {
                return false;
            }
            case DEORBIT -> {
                spacecraft.deorbit();
                return true;
            }
        }
        return true;
    }

    /**
     * @param instruments
     *                    the names of the spacecraft's instruments
     */
    public ITextComponent describe(List<String> instruments) {
        String key = "susy.spacecraft.step." + this.type.name().toLowerCase(Locale.ROOT);
        return switch (this.type) {
            case ACTION -> {
                ITextComponent action = new TextComponentTranslation("susy.spacecraft.action." + getAction());
                ITextComponent text = new TextComponentTranslation(key,
                        SpacecraftInstrument.getDisplayName(instruments, getInstrument()), action);
                if (this.data.getCompoundTag("settings").hasKey(ActionSetting.LANDING_X.name)) {
                    text.appendText(String.format(" (%s, %s)", getSetting(ActionSetting.LANDING_X),
                            getSetting(ActionSetting.LANDING_Z)));
                }
                yield text;
            }
            case TRAVEL -> new TextComponentTranslation(key, getBodyName(getDestination()));
            case WAIT_TIME -> new TextComponentTranslation(key,
                    String.format("%d:%02d", getSeconds() / 60, getSeconds() % 60));
            case WAIT_INSTRUMENT -> new TextComponentTranslation(key,
                    SpacecraftInstrument.getDisplayName(instruments, getInstrument()));
            case WAIT_CHARGE -> new TextComponentTranslation(key, getPercent());
            case WAIT_CONFIRMATION, DEORBIT -> new TextComponentTranslation(key);
        };
    }

    public static ITextComponent getBodyName(int dimension) {
        Planetoid body = Planetoid.fromDimension(dimension);
        return body == null ? new TextComponentString("?") : new TextComponentTranslation(body.getTranslationKey());
    }

    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = this.data.copy();
        tag.setString("type", this.type.name());
        return tag;
    }

    public static ProgramStep fromNBT(NBTTagCompound tag) {
        NBTTagCompound data = tag.copy();
        data.removeTag("type");
        for (Type type : Type.values()) {
            if (type.name().equals(tag.getString("type"))) {
                return new ProgramStep(type, data);
            }
        }
        // Whatever this used to be, somebody should look at it before the program continues
        return create(Type.WAIT_CONFIRMATION);
    }
}
