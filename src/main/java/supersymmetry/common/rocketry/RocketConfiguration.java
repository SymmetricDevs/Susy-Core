package supersymmetry.common.rocketry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraftforge.common.util.Constants;

import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.common.rocketry.spacecraft.SpacecraftInstrument;
import supersymmetry.common.rocketry.spacecraft.SpacecraftProgram;

/**
 * Everything that a rocket has to be told before launch. This is written with the rocket configurer for the instruments
 * of a particular blueprint, and then applied to rockets by the launch sites and the rocket programmer.
 */
public class RocketConfiguration {

    /** Also read by the success calculation. */
    private static final String TURN_ALTITUDE_KEY = "turn_altitude";
    private static final float DEFAULT_TURN_ALTITUDE = 50;

    /** In km. */
    private float turnAltitude = DEFAULT_TURN_ALTITUDE;
    /** The instruments that the program was written for. Empty if no blueprint has been read yet. */
    private List<String> instruments = new ArrayList<>();
    private SpacecraftProgram program = new SpacecraftProgram();
    /** Of whoever wrote the program, who will also own the spacecraft. */
    private Ownership ownership = Ownership.NONE;

    public float getTurnAltitude() {
        return this.turnAltitude;
    }

    public void setTurnAltitude(float turnAltitude) {
        this.turnAltitude = turnAltitude;
    }

    public List<String> getInstruments() {
        return this.instruments;
    }

    public void setInstruments(List<String> instruments) {
        this.instruments = instruments;
    }

    public SpacecraftProgram getProgram() {
        return this.program;
    }

    public Ownership getOwnership() {
        return this.ownership;
    }

    public void setOwnership(Ownership ownership) {
        this.ownership = ownership;
    }

    /**
     * @param rocket
     *               the blueprint tag of the rocket
     * @return whether the rocket has the right instruments for the program, and can fly all of it
     */
    public boolean fits(int startingDimension, NBTTagCompound rocket, int travelBudget) {
        AbstractRocketBlueprint blueprint = AbstractRocketBlueprint.fromTag(rocket);
        if (blueprint == null) {
            return false;
        }
        List<String> installed = SpacecraftInstrument.listNames(blueprint);
        return installed.equals(this.instruments) &&
                this.program.findProblems(installed, Collections.emptySet(), startingDimension, travelBudget)
                        .isEmpty();
    }

    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setFloat(TURN_ALTITUDE_KEY, this.turnAltitude);
        NBTTagList list = new NBTTagList();
        for (String instrument : this.instruments) {
            list.appendTag(new NBTTagString(instrument));
        }
        tag.setTag("instruments", list);
        tag.setTag("program", this.program.writeToNBT());
        Ownership.writeToNBT(this.ownership, tag, "ownership");
        return tag;
    }

    public static RocketConfiguration fromNBT(NBTTagCompound tag) {
        RocketConfiguration configuration = new RocketConfiguration();
        if (tag.hasKey(TURN_ALTITUDE_KEY)) {
            configuration.turnAltitude = tag.getFloat(TURN_ALTITUDE_KEY);
        }
        NBTTagList list = tag.getTagList("instruments", Constants.NBT.TAG_STRING);
        for (int i = 0; i < list.tagCount(); i++) {
            configuration.instruments.add(list.getStringTagAt(i));
        }
        configuration.program = SpacecraftProgram.fromNBT(tag.getCompoundTag("program"));
        configuration.ownership = Ownership.readFromNBT(tag, "ownership");
        return configuration;
    }
}
