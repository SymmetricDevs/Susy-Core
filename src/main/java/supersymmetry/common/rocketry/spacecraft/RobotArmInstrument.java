package supersymmetry.common.rocketry.spacecraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.items.ItemHandlerHelper;

import gregtech.api.recipes.Recipe;
import supersymmetry.api.recipes.SuSyRecipeMaps;
import supersymmetry.api.space.Planetoid;

/**
 * Collects scrap from orbit into the cargo hold, once.
 */
public class RobotArmInstrument extends SpacecraftInstrument {

    /** What is being collected, or does not fit into the cargo hold yet. */
    private final List<ItemStack> collecting = new ArrayList<>();
    private double secondsLeft;

    protected RobotArmInstrument(String name) {
        super(name);
        addAction("collect", ActionKind.SINGLE_USE, (spacecraft, args) -> {
            collect(spacecraft);
            return null;
        });
    }

    private void collect(Spacecraft spacecraft) {
        if (isBusy()) {
            throw new SpacecraftException("busy");
        }
        if (spacecraft.getCargo().isFull()) {
            throw new SpacecraftException("cargo_full");
        }
        Planetoid body = spacecraft.getBody();
        Recipe recipe = body == null ? null : SuSyRecipeMaps.SALVAGING_RECIPES.findRecipe(1,
                Collections.singletonList(body.getDisplayItem()), Collections.emptyList(), false);
        if (recipe != null) {
            for (ItemStack output : recipe.getResultItemOutputs(0, 0, SuSyRecipeMaps.SALVAGING_RECIPES)) {
                int count = (int) Math.round(output.getCount() * spacecraft.getCollectionEfficiency());
                while (count > 0) {
                    int stackSize = Math.min(count, output.getMaxStackSize());
                    this.collecting.add(ItemHandlerHelper.copyStackWithSize(output, stackSize));
                    count -= stackSize;
                }
            }
        }
        if (this.collecting.isEmpty()) {
            throw new SpacecraftException("nothing_to_collect");
        }
        this.secondsLeft = recipe.getDuration() / 20.0;
    }

    @Override
    public boolean isBusy() {
        return !this.collecting.isEmpty();
    }

    @Override
    public boolean canBeBusy() {
        return true;
    }

    @Override
    protected void checkProgress(Spacecraft spacecraft) {
        super.checkProgress(spacecraft);
        if (isBusy() && this.secondsLeft <= 0 && spacecraft.getCargo().isFull()) {
            throw new SpacecraftException("cargo_full");
        }
    }

    @Override
    protected void update(Spacecraft spacecraft, double seconds) {
        if (!isBusy()) {
            return;
        }
        this.secondsLeft -= seconds;
        if (this.secondsLeft > 0) {
            return;
        }
        while (isBusy() && !spacecraft.getCargo().isFull()) {
            spacecraft.getCargo().insertItem(0, this.collecting.remove(0), false);
        }
        if (!isBusy()) {
            spend(spacecraft);
        }
    }

    @Override
    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = super.writeToNBT();
        tag.setDouble("secondsLeft", this.secondsLeft);
        NBTTagList list = new NBTTagList();
        for (ItemStack stack : this.collecting) {
            list.appendTag(stack.serializeNBT());
        }
        tag.setTag("collecting", list);
        return tag;
    }

    @Override
    protected void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.secondsLeft = tag.getDouble("secondsLeft");
        NBTTagList list = tag.getTagList("collecting", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < list.tagCount(); i++) {
            this.collecting.add(new ItemStack(list.getCompoundTagAt(i)));
        }
    }
}
