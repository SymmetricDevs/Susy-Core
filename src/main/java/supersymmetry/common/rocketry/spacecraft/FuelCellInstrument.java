package supersymmetry.common.rocketry.spacecraft;

import net.minecraft.nbt.NBTTagCompound;

/**
 * Supplies power until its reactants run out. It idles while the batteries are full.
 */
public class FuelCellInstrument extends SpacecraftInstrument {

    /** In seconds of full output. */
    private static final double INITIAL_REACTANTS = 24 * 60 * 60;

    private double reactants = INITIAL_REACTANTS;

    protected FuelCellInstrument(String name) {
        super(name);
        addAction("getReactants", ActionKind.QUERY, (spacecraft, args) -> this.reactants / INITIAL_REACTANTS);
    }

    @Override
    protected double producePower(Spacecraft spacecraft, double seconds) {
        if (this.reactants <= 0 || spacecraft.getEnergy() >= spacecraft.getEnergyCapacity()) {
            return 0;
        }
        this.reactants = Math.max(0, this.reactants - seconds);
        return super.producePower(spacecraft, seconds);
    }

    @Override
    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = super.writeToNBT();
        tag.setDouble("reactants", this.reactants);
        return tag;
    }

    @Override
    protected void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.reactants = tag.getDouble("reactants");
    }
}
