package supersymmetry.common.rocketry.spacecraft;

import net.minecraft.nbt.NBTTagCompound;

/**
 * Takes cargo and, unless it only goes one way, the crew down to the surface. The spacecraft itself stays in orbit.
 */
public class LanderInstrument extends SpacecraftInstrument {

    /** Whether the crew is still expected to come back with this. */
    private boolean away = false;

    protected LanderInstrument(String name) {
        super(name);
        addAction("land", ActionKind.SINGLE_USE, (spacecraft, args) -> {
            this.away = SpacecraftTransport.descend(spacecraft, this, (Integer) args[0], (Integer) args[1],
                    (CargoFilter) args[2]);
            spend(spacecraft);
            return null;
        }, ActionSetting.LANDING_X, ActionSetting.LANDING_Z, ActionSetting.CARGO);
    }

    public boolean canCarryCrew() {
        return !getName().equals("lander_one_way");
    }

    /**
     * @return whether this can only land on bodies with an atmosphere
     */
    public boolean needsAtmosphere() {
        return getName().equals("earth_landing_system");
    }

    /**
     * Called when the crew is back in orbit.
     */
    void onReturn() {
        this.away = false;
    }

    @Override
    public boolean isBusy() {
        return this.away;
    }

    /**
     * Only landers that can bring the crew back are worth waiting for.
     */
    @Override
    public boolean canBeBusy() {
        return canCarryCrew() && !needsAtmosphere();
    }

    @Override
    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = super.writeToNBT();
        tag.setBoolean("away", this.away);
        return tag;
    }

    @Override
    protected void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.away = tag.getBoolean("away");
    }
}
