package supersymmetry.api.items;

import static net.minecraftforge.fluids.capability.templates.FluidHandlerItemStack.FLUID_NBT_KEY;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.INBTSerializable;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.IFluidHandlerItem;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import org.jetbrains.annotations.NotNull;

import gregtech.api.GTValues;
import gregtech.api.block.machines.BlockMachine;
import gregtech.api.unification.FluidUnifier;
import gregtech.api.unification.OreDictUnifier;
import gregtech.api.unification.material.Material;
import gregtech.api.unification.stack.ItemMaterialInfo;
import gregtech.api.unification.stack.MaterialStack;
import gregtech.api.util.ItemStackHashStrategy;
import it.unimi.dsi.fastutil.Hash;
import it.unimi.dsi.fastutil.objects.ObjectOpenCustomHashSet;
import supersymmetry.api.rocketry.WeightedBlock;
import supersymmetry.api.util.SuSyUtility;

public class CargoItemStackHandler implements IItemHandler, INBTSerializable<NBTTagCompound> {

    private int maxVolume;
    private int maxWeight;
    private int currentVolume = 0;
    private int currentWeight = 0;

    private boolean loading = true;
    private static final ItemStackHashStrategy STACK_STRATEGY = ItemStackHashStrategy.comparingAllButCount();
    private final ObjectOpenCustomHashSet<List<ItemStack>> cargo = new ObjectOpenCustomHashSet<>(
            new CargoHashStrategy());

    @Override
    public NBTTagCompound serializeNBT() {
        NBTTagCompound nbt = new NBTTagCompound();
        nbt.setInteger("cargoSize", cargo.size());
        nbt.setInteger("currentVolume", currentVolume);
        nbt.setInteger("currentWeight", currentWeight);
        nbt.setBoolean("loading", loading);
        nbt.setInteger("maxVolume", maxVolume);
        nbt.setInteger("maxWeight", maxWeight);

        List<List<ItemStack>> cargoList = new ArrayList<>(cargo);
        for (int i = 0; i < Math.min(cargo.size(), maxVolume); i++) {
            List<ItemStack> itemType = cargoList.get(i);
            NBTTagCompound itemNbt = new NBTTagCompound();
            itemNbt.setInteger("size", itemType.size());
            for (int j = 0; j < itemType.size(); j++) {
                itemNbt.setTag("item" + j, itemType.get(j).serializeNBT());
            }
            nbt.setTag("entry" + i, itemNbt);
        }
        return nbt;
    }

    @Override
    public void deserializeNBT(NBTTagCompound nbt) {
        if (nbt == null || nbt.tagMap.size() == 0)
            return;
        this.maxVolume = nbt.getInteger("maxVolume");
        this.maxWeight = nbt.getInteger("maxWeight");
        this.currentVolume = nbt.getInteger("currentVolume");
        this.currentWeight = nbt.getInteger("currentWeight");
        this.loading = nbt.getBoolean("loading");
        this.cargo.clear();

        for (int i = 0; i < Math.min(nbt.getInteger("cargoSize"), maxVolume); i++) {
            NBTTagCompound itemNbt = nbt.getCompoundTag("entry" + i);
            int size = itemNbt.getInteger("size");
            List<ItemStack> itemType = new ArrayList<>();
            for (int j = 0; j < size; j++) {
                itemType.add(new ItemStack(itemNbt.getCompoundTag("item" + j)));
            }
            cargo.add(itemType);
        }
    }

    public void clear() {
        this.cargo.clear();
        this.currentVolume = 0;
        this.currentWeight = 0;
    }

    public boolean isEmpty() {
        return this.cargo.isEmpty();
    }

    public void takeFromExposedStack(@NotNull ItemStack stack) {
        if (cargo.isEmpty()) {
            return;
        }
        ItemStack actual = cargo.iterator().next().getLast();
        if (actual.getCount() - stack.getCount() > 0) {
            extractItem(0, actual.getCount() - stack.getCount(), false);
        }
    }

    public static class CargoHashStrategy implements Hash.Strategy<List<ItemStack>> {

        @Override
        public int hashCode(List<ItemStack> o) {
            if (o.isEmpty()) {
                return 0;
            }
            return STACK_STRATEGY.hashCode(o.get(0));
        }

        @Override
        public boolean equals(List<ItemStack> a, List<ItemStack> b) {
            if (a == null || b == null) {
                return a == b;
            }
            if (a.isEmpty() || b.isEmpty()) {
                return a.isEmpty() && b.isEmpty();
            }
            return STACK_STRATEGY.equals(a.get(0), b.get(0));
        }
    }

    private List<ItemStack> getBucketForItem(ItemStack stack) {
        // Dummy list
        List<ItemStack> bucket = new ArrayList<>(1);
        bucket.add(stack);
        return cargo.get(bucket);
    }

    public CargoItemStackHandler(int maxVolume, int maxWeight) {
        this.maxVolume = Math.min(maxVolume, 128); // sorry
        this.maxWeight = maxWeight;
    }

    @Override
    public int getSlots() {
        return 1;
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        if (!SuSyUtility.isAllowedItemForSpace(stack))
            return stack;
        int mass = getMassPerItem(stack);
        List<ItemStack> bucket = getBucketForItem(stack);
        int remainingWeight = maxWeight - currentWeight;
        int maxAddition = Math.min(stack.getCount(), remainingWeight / mass);
        maxAddition = Math.min(maxAddition, this.getSlotLimit(0));
        int overflowAmount = 0;
        boolean needsNewBucket = false;
        if (bucket == null) {
            bucket = new ArrayList<>(1);
            needsNewBucket = true;
            if (maxVolume <= currentVolume) {
                return stack;
            }
        }

        if (!needsNewBucket) {
            ItemStack currentStack = bucket.getLast();
            overflowAmount = currentStack.getCount() + stack.getCount() - currentStack.getMaxStackSize();
            if (overflowAmount > 0 && maxVolume <= currentVolume) {
                maxAddition = Math.min(maxAddition, currentStack.getMaxStackSize() - stack.getCount());
            }
        }

        if (!simulate && maxAddition > 0) {
            if (overflowAmount > 0) {
                // Fill up the last bucket, and add a new one for overflow
                bucket.getLast().setCount(bucket.getLast().getMaxStackSize());
                bucket.add(ItemHandlerHelper.copyStackWithSize(stack, overflowAmount));
                currentVolume++;
            } else if (needsNewBucket) {
                // Just add the new cargo slot
                bucket.add(stack);
                cargo.add(bucket);
                currentVolume++;
            } else {
                // Add to the last bucket like normal
                bucket.getLast().setCount(bucket.getLast().getCount() + maxAddition);
            }
            currentWeight += maxAddition * mass;
        }
        return ItemHandlerHelper.copyStackWithSize(stack, stack.getCount() - maxAddition);
    }

    // Returned in grams
    public static int getMassPerItem(ItemStack item) {
        // GTCEu mass info
        ItemMaterialInfo info = OreDictUnifier.getMaterialInfo(item);
        int currentMass = 0;
        if (info != null) {
            currentMass += (int) (info.getMaterials().stream()
                    .mapToLong((stack) -> stack.material.getMass() * stack.amount).sum() / (GTValues.M / 36));
        } else {
            MaterialStack stack = OreDictUnifier.getMaterial(item);
            if (stack != null && stack.material.getMaterialComponents() != null) { // marker materials grr
                currentMass += (int) (stack.material.getMass() * stack.amount / (GTValues.M / 36));
            } else {
                currentMass += 98 * 36 * 4; // default Tc mass times 36 times another fudge factor
            }
        }

        if (item.getItem() instanceof ItemBlock bItem && bItem.getBlock() instanceof BlockMachine) {
            currentMass *= 10; // we do a little trolling
        }

        if (item.getItem() instanceof ItemBlock bItem && bItem.getBlock() instanceof WeightedBlock<?> block) {
            currentMass = (int) Math.ceil(block.getMass(item) * 1000);
        }

        // deliberately set masses should override the generated ones, but still take fluids into account
        int mass = ItemMassRegistry.getMass(item);
        if (mass != 0) {
            currentMass = mass;
        }

        NBTTagCompound tag = item.getTagCompound();
        IFluidHandlerItem fluidHandlerItem = item.getCapability(CapabilityFluidHandler.FLUID_HANDLER_ITEM_CAPABILITY,
                null);
        if (fluidHandlerItem != null) {
            for (IFluidTankProperties t : fluidHandlerItem.getTankProperties()) {
                FluidStack fluid = t.getContents();
                currentMass += getFluidMass(fluid);
            }
        } else if (tag != null && tag.hasKey(FLUID_NBT_KEY, Constants.NBT.TAG_COMPOUND)) {
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(tag.getCompoundTag(FLUID_NBT_KEY));
            currentMass += getFluidMass(fluid);
        }
        return currentMass;
    }

    public static int getMass(ItemStack item) {
        return getMassPerItem(item) * item.getCount();
    }

    private static int getFluidMass(FluidStack fluid) {
        if (fluid == null || fluid.amount == 0)
            return 0;
        Material mat = FluidUnifier.getMaterialFromFluid(fluid.getFluid());
        if (mat == null) {
            return (fluid.amount * 98 * 4) / 144;
        }
        return (int) (mat.getMass() * fluid.amount / 144);
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (cargo.isEmpty())
            return ItemStack.EMPTY;
        // Get just any item
        List<ItemStack> bucket = cargo.iterator().next();
        ItemStack last = bucket.getLast();
        int actuallyRemoved = Math.min(last.getCount(), amount);
        if (!simulate) {
            int mass = getMassPerItem(last);
            int massRemoval = actuallyRemoved * mass;
            currentWeight -= massRemoval;
            if (actuallyRemoved == last.getCount()) {
                currentVolume--;
                bucket.removeLast();
                if (bucket.isEmpty()) {
                    cargo.removeIf(List::isEmpty); // it does not like mutating hash codes
                }
            } else {
                last.setCount(last.getCount() - actuallyRemoved);
            }
        }
        return ItemHandlerHelper.copyStackWithSize(last, actuallyRemoved);
    }

    /**
     * Moves everything that matches the filter, as far as there is space for it.
     */
    public void moveTo(CargoItemStackHandler target, Predicate<ItemStack> filter) {
        // Taken out first, as the hash of a bucket must not change while it is in the set
        List<List<ItemStack>> buckets = new ArrayList<>();
        this.cargo.removeIf(bucket -> !bucket.isEmpty() && filter.test(bucket.get(0)) && buckets.add(bucket));
        for (List<ItemStack> bucket : buckets) {
            while (!bucket.isEmpty() && !target.isFull()) {
                ItemStack stack = bucket.getLast();
                int mass = getMassPerItem(stack);
                int moved = stack.getCount() - target.insertItem(0, stack.copy(), false).getCount();
                this.currentWeight -= moved * mass;
                if (moved < stack.getCount()) {
                    stack.shrink(moved);
                    break;
                }
                bucket.removeLast();
                this.currentVolume--;
            }
            if (!bucket.isEmpty()) {
                this.cargo.add(bucket);
            }
        }
    }

    /**
     * Overwrites this handler's contents with a snapshot received from the server
     * via {@link supersymmetry.common.entities.EntityLander.CargoSyncHandler}.
     * Client-side only: it collapses the real multi-bucket cargo down to whatever
     * is visible in the GUI, since the client only needs to render the exposed
     * stack, not track every distinct item type on board.
     */
    public void applyClientSync(ItemStack exposedStack, int currentVolume, int currentWeight) {
        this.cargo.clear();
        if (!exposedStack.isEmpty()) {
            List<ItemStack> bucket = new ArrayList<>(1);
            bucket.add(exposedStack.copy());
            this.cargo.add(bucket);
        }
        this.currentVolume = currentVolume;
        this.currentWeight = currentWeight;
    }

    public ItemStack getExposedStack() {
        if (cargo.isEmpty())
            return ItemStack.EMPTY;
        // Apparently the ItemStack is modified in place
        List<ItemStack> bucket = cargo.iterator().next();
        if (bucket.isEmpty()) {
            return null;
        }
        return bucket.getLast().copy();
    }

    @Override
    public int getSlotLimit(int slot) {
        return 64;
    }

    public boolean isFull() {
        return currentVolume >= maxVolume;
    }

    public int mass() {
        return currentWeight;
    }

    public int getCurrentVolume() {
        return currentVolume;
    }

    public int getMaxVolume() {
        return maxVolume;
    }

    public boolean massTooHigh() {
        return currentWeight * 6 >= maxWeight * 5;
    }
}
