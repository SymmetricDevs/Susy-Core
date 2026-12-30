package supersymmetry.common.rocketry;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.jetbrains.annotations.NotNull;

import gregtech.api.items.itemhandlers.GTItemStackHandler;
import gregtech.api.metatileentity.MetaTileEntity;
import supersymmetry.common.entities.EntityAbstractRocket;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.rocketry.spacecraft.Spacecraft;

/**
 * A single slot holding a rocket configurer, shared by everything that can
 * stamp a program onto a rocket: the rocket programmer, and the optional
 * configurer slot on the launch pads.
 */
public class RocketConfigurerHandler extends GTItemStackHandler {

    public RocketConfigurerHandler(MetaTileEntity metaTileEntity) {
        super(metaTileEntity, 1);
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return SuSyMetaItems.ROCKET_CONFIGURER.getStackForm().isItemEqual(stack);
    }

    /**
     * A configurer that was never written to carries no program, so it is treated
     * as an empty slot.
     */
    public boolean isEmpty() {
        return getStackInSlot(0).isEmpty() || getStackInSlot(0).getTagCompound() == null;
    }

    /**
     * Programs a rocket, or clears its program if this one does not fit so that it cannot launch.
     *
     * @return false if the program does not fit the rocket
     */
    public boolean program(int startingDimension, NBTTagCompound rocketData) {
        if (isEmpty()) {
            return true;
        }
        RocketConfiguration configuration = RocketConfiguration.fromNBT(getStackInSlot(0).getTagCompound());
        if (!configuration.fits(startingDimension, rocketData.getCompoundTag("rocket"),
                Spacecraft.DEFAULT_TRAVEL_BUDGET)) {
            rocketData.removeTag(EntityAbstractRocket.ROCKET_CONFIG_KEY);
            return false;
        }
        rocketData.setTag(EntityAbstractRocket.ROCKET_CONFIG_KEY, configuration.writeToNBT());
        return true;
    }
}
