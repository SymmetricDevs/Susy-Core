package supersymmetry.common.rocketry.spacecraft;

import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.jetbrains.annotations.Nullable;

import gregtech.common.covers.filter.ItemFilter;
import gregtech.common.covers.filter.OreDictionaryItemFilter;
import gregtech.common.covers.filter.SimpleItemFilter;

/**
 * Chooses which cargo to load into a lander, using one of GregTech's item filters. Immutable, unlike those.
 */
public final class CargoFilter implements Predicate<ItemStack> {

    public enum Kind {

        EVERYTHING(() -> null),
        ITEMS(SimpleItemFilter::new),
        ORE_DICTIONARY(OreDictionaryItemFilter::new);

        private final Supplier<@Nullable ItemFilter> factory;

        Kind(Supplier<@Nullable ItemFilter> factory) {
            this.factory = factory;
        }
    }

    public static final CargoFilter EVERYTHING = create(Kind.EVERYTHING);

    private final Kind kind;
    private final boolean blacklist;
    private final @Nullable ItemFilter filter;

    /**
     * @param settings
     *                 in the filter's own format, or null for the defaults
     */
    private CargoFilter(Kind kind, boolean blacklist, @Nullable NBTTagCompound settings) {
        this.kind = kind;
        this.blacklist = blacklist;
        this.filter = kind.factory.get();
        if (this.filter != null && settings != null) {
            this.filter.readFromNBT(settings);
        }
    }

    public static CargoFilter create(Kind kind) {
        return new CargoFilter(kind, false, null);
    }

    /**
     * @param expression
     *                   as in GregTech's ore dictionary filter
     */
    public static CargoFilter oreDictionary(String expression) {
        return create(Kind.ORE_DICTIONARY).withSettings(tag -> tag.setString("OreDictionaryFilter", expression));
    }

    @Override
    public boolean test(ItemStack stack) {
        return this.filter == null || (this.filter.matchItemStack(stack) != null) != this.blacklist;
    }

    public Kind getKind() {
        return this.kind;
    }

    public boolean isBlacklist() {
        return this.blacklist;
    }

    public CargoFilter withBlacklist(boolean blacklist) {
        return new CargoFilter(this.kind, blacklist, getSettings());
    }

    /**
     * @return a copy of the settings, in the filter's own format
     */
    public NBTTagCompound getSettings() {
        NBTTagCompound tag = new NBTTagCompound();
        if (this.filter != null) {
            this.filter.writeToNBT(tag);
        }
        return tag;
    }

    public CargoFilter withSettings(Consumer<NBTTagCompound> change) {
        NBTTagCompound settings = getSettings();
        change.accept(settings);
        return new CargoFilter(this.kind, this.blacklist, settings);
    }

    /**
     * @return what a slot of the item filter contains, which is nothing for other kinds of filters
     */
    public ItemStack getItem(int slot) {
        return this.filter instanceof SimpleItemFilter items ? items.getItemFilterSlots().getStackInSlot(slot) :
                ItemStack.EMPTY;
    }

    public CargoFilter withItem(int slot, ItemStack stack) {
        CargoFilter copy = new CargoFilter(this.kind, this.blacklist, getSettings());
        if (copy.filter instanceof SimpleItemFilter items) {
            ItemStack single = stack.copy();
            single.setCount(Math.min(1, single.getCount()));
            items.getItemFilterSlots().setStackInSlot(slot, single);
        }
        return copy;
    }

    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("kind", this.kind.name());
        tag.setBoolean("blacklist", this.blacklist);
        tag.setTag("settings", getSettings());
        return tag;
    }

    public static CargoFilter fromNBT(NBTTagCompound tag) {
        for (Kind kind : Kind.values()) {
            if (kind.name().equals(tag.getString("kind"))) {
                return new CargoFilter(kind, tag.getBoolean("blacklist"), tag.getCompoundTag("settings"));
            }
        }
        return EVERYTHING;
    }
}
