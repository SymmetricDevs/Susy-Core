package supersymmetry.common.rocketry.spacecraft;

import net.minecraft.nbt.NBTTagCompound;

import org.jetbrains.annotations.Nullable;

/**
 * A setting of an instrument's action. In programs these are stored by name, while commands and computers pass them as
 * arguments in order.
 */
public enum ActionSetting {

    LANDING_X("x"),
    LANDING_Z("z"),
    CARGO("cargo");

    private static final int MAX_COORDINATE = 29_999_000;

    public final String name;

    ActionSetting(String name) {
        this.name = name;
    }

    public Object read(NBTTagCompound settings) {
        if (this == CARGO) {
            return settings.hasKey(this.name) ? CargoFilter.fromNBT(settings.getCompoundTag(this.name)) :
                    CargoFilter.EVERYTHING;
        }
        return settings.getInteger(this.name);
    }

    public void write(NBTTagCompound settings, Object value) {
        if (this == CARGO) {
            settings.setTag(this.name, ((CargoFilter) value).writeToNBT());
        } else {
            settings.setInteger(this.name, (Integer) value);
        }
    }

    /**
     * Makes sense of an argument, which may be a value from {@link #read}, or whatever a command or computer passed.
     */
    public Object parse(@Nullable Object argument) {
        return this == CARGO ? parseCargo(argument) : parseCoordinate(argument);
    }

    private int parseCoordinate(@Nullable Object argument) {
        double value;
        if (argument instanceof Number number) {
            value = number.doubleValue();
        } else {
            try {
                value = Double.parseDouble(String.valueOf(argument));
            } catch (NumberFormatException e) {
                throw new SpacecraftException("bad_setting", this.name);
            }
        }
        if (!(Math.abs(value) <= MAX_COORDINATE)) {
            throw new SpacecraftException("bad_setting", this.name);
        }
        return (int) Math.floor(value);
    }

    /**
     * Accepts an expression for GregTech's ore dictionary filter, where nothing at all means everything.
     */
    private static CargoFilter parseCargo(@Nullable Object argument) {
        if (argument == null) {
            return CargoFilter.EVERYTHING;
        }
        if (argument instanceof CargoFilter filter) {
            return filter;
        }
        return CargoFilter.oreDictionary(argument.toString());
    }
}
