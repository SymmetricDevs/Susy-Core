package supersymmetry.common.rocketry;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;

import org.jetbrains.annotations.Nullable;

import supersymmetry.api.space.Planetoid;
import supersymmetry.common.entities.EntityAbstractRocket;

/*
 * Treat this class like a record.
 */
public class RocketConfiguration {

    /**
     * The delta-v budget every launch site currently programs with.
     */
    // TODO: derive this from the rocket's tier instead of assuming everything is a
    // Soyuz
    public static final int DEFAULT_BUDGET = 2;

    public enum DestinationType {
        Landing,
        Orbit
    }

    // FIXME: add turn altitude selector (in km)
    public static class MissionConfiguration {

        public final int dimension;
        public final int altitude;
        public final BlockPos landingPos;
        public final DestinationType destinationType;

        public MissionConfiguration(NBTTagCompound landing) {
            this.dimension = landing.getInteger("dimension");
            this.landingPos = new BlockPos(landing.getInteger("landing_x"), landing.getInteger("landing_y"),
                    landing.getInteger("landing_z"));
            this.destinationType = DestinationType.values()[landing.getInteger("destination_type")];
            this.altitude = landing.getInteger("altitude");
        }

        public NBTTagCompound serialize() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("dimension", dimension);
            tag.setInteger("landing_x", landingPos.getX());
            tag.setInteger("landing_y", landingPos.getY());
            tag.setInteger("landing_z", landingPos.getZ());
            tag.setInteger("destination_type", destinationType.ordinal());
            tag.setInteger("altitude", altitude);
            return tag;
        }

        public int getDimension() {
            return this.dimension;
        }

        public boolean isDefault() {
            return this.landingPos.getX() == 0 && this.landingPos.getZ() == 0 && this.landingPos.getY() == 0 &&
                    this.destinationType == DestinationType.Landing;
        }
    }

    public final float turnAltitude;
    private final List<MissionConfiguration> missions = new ArrayList<>();

    public RocketConfiguration(NBTTagCompound tag) {
        float tempTurnAlt = 0;
        for (int i = 0; i < 10; i++) {
            NBTTagCompound missionTag = tag.getCompoundTag("page_" + i);
            if (i == 0) {
                tempTurnAlt = missionTag.getFloat("turn_altitude");
            }
            if (!missionTag.isEmpty()) {
                MissionConfiguration config = new MissionConfiguration(missionTag);
                if (i == 0 || !config.isDefault())
                    missions.add(new MissionConfiguration(missionTag));
            }
        }
        turnAltitude = tempTurnAlt;
    }

    public RocketConfiguration(List<MissionConfiguration> config) {
        this.missions.addAll(config);
        turnAltitude = 0;
    }

    public void applyTo(NBTTagCompound rocketData) {
        rocketData.setTag(EntityAbstractRocket.ROCKET_CONFIG_KEY, serialize());
    }

    public NBTTagCompound serialize() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setFloat("turn_altitude", turnAltitude);
        for (int i = 0; i < missions.size(); i++) {
            tag.setTag("page_" + i, missions.get(i).serialize());
        }
        return tag;
    }

    public float getTurnAltitude() {
        return this.turnAltitude;
    }

    public static RocketConfiguration empty() {
        return new RocketConfiguration(Collections.emptyList());
    }

    public boolean setBudget(int startingDim, int budget) {
        // To go between two bodies within the same planetary system requires a budget
        // of 1
        // And to go between two bodies in the same solar system requires a budget of 3

        // Get all dimensions in a row
        List<Integer> dimensions = new ArrayList<>();
        dimensions.add(startingDim);
        dimensions.addAll(missions.stream().map(MissionConfiguration::getDimension).collect(Collectors.toList()));
        int budgetUsed = 0;
        for (int i = 0; i < dimensions.size() - 1; i++) {
            Planetoid parent1 = getPlanetarySystem(dimensions.get(i));
            Planetoid parent2 = getPlanetarySystem(dimensions.get(i + 1));
            if (parent1 == null || parent2 == null) {
                budgetUsed += 10;
            } else if (parent1 == parent2) {
                budgetUsed += 1;
            } else if (parent1.getStarSystem() == parent2.getStarSystem()) {
                budgetUsed += 3;
            } else {
                budgetUsed += 8;
            }

            if (budgetUsed > budget) {
                // Hop i is what mission i flies, so remove it and everything after it.
                this.missions.subList(i, this.missions.size()).clear();
                return false;
            }
        }
        return true;
    }

    private static @Nullable Planetoid getPlanetarySystem(int dimension) {
        Planetoid body = Planetoid.fromDimension(dimension);
        return body == null ? null : body.getPlanetarySystem();
    }

    public RocketConfiguration clipAt(MissionConfiguration clip) {
        return new RocketConfiguration(this.missions.subList(this.missions.indexOf(clip) + 1, this.missions.size()));
    }

    public boolean isEmpty() {
        return this.missions.isEmpty();
    }

    public List<MissionConfiguration> getMissions() {
        return this.missions;
    }
}
