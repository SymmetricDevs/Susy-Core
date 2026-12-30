package supersymmetry.common.rocketry.rockets;

import static supersymmetry.SuSyValues.GRAVITATIONAL_CONSTANT;
import static supersymmetry.api.rocketry.NozzleFlow.GAS_CONSTANT;
import static supersymmetry.api.space.CelestialObjects.*;
import static supersymmetry.common.rocketry.SuccessCalculation.augmentSuccess;

import java.util.*;
import java.util.function.Function;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.util.Constants.NBT;

import supersymmetry.api.rocketry.fuels.RocketFuelEntry;
import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.api.rocketry.rockets.ComponentValidationResult;
import supersymmetry.api.rocketry.rockets.IAFSImprovable;
import supersymmetry.api.rocketry.rockets.RocketStage;
import supersymmetry.api.space.Planetoid;
import supersymmetry.common.entities.EntityAbstractRocket;
import supersymmetry.common.rocketry.SuccessCalculation;
import supersymmetry.common.world.WorldProviderPlanet;

public class SimpleStagedRocketBlueprint extends AbstractRocketBlueprint implements IAFSImprovable {

    public static class Builder {

        String name;
        ResourceLocation location;
        int stageCount = 0;
        public List<RocketStage> stages = new ArrayList<>();
        boolean solidRocket = false;

        public Builder(String name) {
            this.name = name;
        }

        public Builder entityResourceLocation(ResourceLocation rocket) {
            this.location = rocket;
            return this;
        }

        public Builder stage(RocketStage stage) {
            this.stages.add(stage);
            List<Integer> l = new ArrayList<>();
            l.add(stageCount);
            stageCount++;

            return this;
        }

        public Builder solidRocket() {
            this.solidRocket = true;
            return this;
        }

        public Function<AbstractRocketBlueprint, ComponentValidationResult> componentValidationFunction;

        public Builder componentValidationFunction(Function<AbstractRocketBlueprint, ComponentValidationResult> f) {
            this.componentValidationFunction = f;
            return this;
        }

        public SimpleStagedRocketBlueprint build() {
            SimpleStagedRocketBlueprint blueprint = new SimpleStagedRocketBlueprint(name, location);
            blueprint.setStages(stages);
            blueprint.solidRocket(solidRocket);
            blueprint.setComponentValidationFunction(componentValidationFunction);
            assert blueprint.isFullBlueprint() : "full blueprint produced by the builder, thats not meant to happen :C";
            return blueprint;
        }
    }

    private void solidRocket(boolean solidRocket) {
        this.solidRocket = solidRocket;
    }

    public long AFSimprovement = 0;
    public boolean solidRocket = false;

    public SimpleStagedRocketBlueprint(String name, ResourceLocation entity) {
        super(name, entity);
    }

    public long getAFSImprovement() {
        return AFSimprovement;
    }

    public void setAFSImprovement(long a) {
        this.AFSimprovement = a;
    }

    @Override
    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        boolean complete = this.isFullBlueprint();
        NBTTagList stageList = new NBTTagList();
        if (complete) {
            this.getStages().stream().forEach(x -> stageList.appendTag(x.writeToNBT()));
            tag.setTag("stages", stageList);
        }

        tag.setString("name", this.getName());
        tag.setBoolean("buildstat", complete);

        tag.setLong("AFSimprovement", this.AFSimprovement);
        tag.setDouble("maxVolume", this.getFuelVolume());
        tag.setDouble("maxCargoVolume", this.getCargoVolume());
        NBTTagCompound instrumentList = new NBTTagCompound();
        this.getInstruments().forEach(instrumentList::setInteger);
        tag.setTag(INSTRUMENTS_KEY, instrumentList);
        tag.setBoolean("solidRocket", solidRocket);

        return tag;
    }

    @Override
    public boolean readFromNBT(NBTTagCompound tag) {
        if (!tag.hasKey("name", NBT.TAG_STRING))
            return false;
        if (!tag.hasKey("buildstat"))
            return false;
        this.stages.clear();

        this.setName(tag.getString("name"));
        if (tag.getBoolean("buildstat")) {
            boolean ok = tag.getTagList("stages", NBT.TAG_COMPOUND).tagList.stream().map(x -> (NBTTagCompound) x)
                    .map(comp -> {
                        RocketStage s = new RocketStage();
                        if (s.readFromNBT(comp)) {
                            this.stages.add(s);
                            return true;
                        }
                        return false;
                    }).allMatch(Boolean::booleanValue);
            if (!ok)
                return false;
        } else {
            for (RocketStage registered : AbstractRocketBlueprint.getRegistered(name).stages) {
                this.stages.add((RocketStage) registered.clone());
            }
        }
        this.setName(tag.getString("name"));
        this.AFSimprovement = tag.getLong("AFSimprovement");
        this.solidRocket = tag.getBoolean("solidRocket");

        return true;
    }

    // lobotomized version of the function below to only take in the blueprint
    public SuccessCalculation.AFSStats calculateInitialSuccess(Planetoid planet, RocketFuelEntry fuel,
                                                               double turnAltitude, double cargoMass,
                                                               long augmentation) {
        SuccessCalculation.AFSStats initStats = simulateRocketTakeoff(planet, fuel, turnAltitude, cargoMass);
        double success = initStats.success();
        success *= Math.pow(0.995, this.getEngineCount());

        success *= this.getGuidanceMultiplier();
        double redundancyMult = Math.clamp(0.85 + 0.35 * Math.pow(this.getRedundancy(), 0.625), 0.85, 1.2);
        success = Math.max(0, success);

        success = augmentSuccess(success, augmentation);
        success *= redundancyMult;

        success = Math.clamp(success, 0.0, 1.0);

        return new SuccessCalculation.AFSStats(success, initStats.mass(), initStats.fuelMass(), initStats.deltaV(),
                initStats.dragCoefficient(), initStats.sepAltitudes(), initStats.sepTimes(),
                initStats.burnoutSpeed(), initStats.burnoutHorizontalSpeed());
    }

    public SuccessCalculation.LaunchResult calculateSuccess(EntityAbstractRocket rocket, long augmentation) {
        NBTTagCompound rocketnbt = rocket.getEntityData();
        NBTTagCompound configTag = rocketnbt.getCompoundTag(EntityAbstractRocket.ROCKET_CONFIG_KEY);
        double turnAltitude = configTag.getFloat("turn_altitude");
        Planetoid launchSite = EARTH;
        if (rocket.world.provider instanceof WorldProviderPlanet) {
            launchSite = Planetoid.PLANETOIDS.inverse().get(rocket.world.provider.getDimension());
        }
        SuccessCalculation.AFSStats stats = simulateRocketTakeoff(launchSite, rocket.getFuel(),
                turnAltitude, rocket.getCargoMass());
        double success = stats.success();

        // Number of engines
        success *= Math.pow(0.995, this.getEngineCount());

        // Guidance system
        double weatherChallenge = rocket.world.rainingStrength + rocket.world.thunderingStrength;
        success *= (this.getGuidanceMultiplier() - (weatherChallenge * (1 - this.getGuidanceMultiplier())));

        // Redundancy
        double redundancyMult = Math.clamp(0.85 + 0.35 * Math.pow(this.getRedundancy(), 0.625), 0.85, 1.2);

        success = Math.max(0, success);
        success = augmentSuccess(success, augmentation);
        success *= redundancyMult; // afs can't fix technical unreliabilities :tr:

        success = Math.clamp(success, 0.0, 1.0);

        if (Math.random() < success) {
            return SuccessCalculation.LaunchResult.LAUNCHES;
        } else {
            double engineActivity = stats.fuelMass() * this.getEngineCount();
            double chanceExplosion = 1 - Math.exp(-engineActivity / 10000000);
            return Math.random() < chanceExplosion ? SuccessCalculation.LaunchResult.EXPLODES :
                    SuccessCalculation.LaunchResult.CRASHES;
        }
    }

    public SuccessCalculation.AFSStats simulateRocketTakeoff(Planetoid planet, RocketFuelEntry fuel,
                                                             double turnAltitude, double cargoMass) {
        turnAltitude *= 1000;
        int time = 0; // seconds
        double dryMass = cargoMass;
        double fuelMass = 0;
        if (this.isSolidRocket()) {
            // hardcode
            return new SuccessCalculation.AFSStats(Math.clamp(getFuelVolume() / 2 - 5, 0, 1),
                    10000, 100000, 10000, 0.01, Collections.emptyList(), Collections.emptyList(),
                    10000, 10000);
        }

        LinkedHashMap<RocketStage, Double> activeStages = new LinkedHashMap<>(); // stage, remaining fuel mass
        LinkedHashMap<RocketStage, Double> remainingStages = new LinkedHashMap<>();
        for (RocketStage stage : this.stages) {
            remainingStages.put(stage, stage.getFuelCapacity() * fuel.getDensity());
            dryMass += stage.getMass();
            fuelMass += stage.getFuelCapacity() * fuel.getDensity();
        }

        double speed = 0; // m/s, speed along gravity direction

        double horizontalSpeed = 2 * Math.PI * planet.getRadius() * EARTH_RADIUS /
                (planet.getRotationPeriod() * EARTH_SIDEREAL_ROTATION_PERIOD);
        // speed perpendicular to gravity direction
        // we'll be nice and assume the player is always launching from the equator
        double altitude = 0; // m
        double headingAngle = 0; // angle between -gravity and thrust vectors
        double orbitalSpeed = Math.sqrt((GRAVITATIONAL_CONSTANT * planet.getMass() * EARTH_MASS) /
                (planet.getRadius() * EARTH_RADIUS + planet.getLowOrbitAltitude())); // the minimum speed to remain in
                                                                                     // orbit for this planet

        double dragCoeff = this.getMaxRadius() / this.getHeight() + this.getTotalRadiusMismatch() / 200.0;
        // it's stupid but I'm not gonna implement actual aerodynamics

        List<Double> stageSepAltitudes = new ArrayList<>();
        List<Double> stageSepTimes = new ArrayList<>();

        while (!remainingStages.isEmpty() ||
                (!activeStages.isEmpty() && activeStages.firstEntry().getKey().getEngineCount() > 0)) { //
            // ignite stages when previous ones have burned out
            if (activeStages.isEmpty()) {
                Map.Entry<RocketStage, Double> entry = remainingStages.pollFirstEntry();
                activeStages.put(entry.getKey(), entry.getValue());
            }
            // I'm assuming all parallel-burning stages are going to be called "boosters" in the future
            if (activeStages.size() == 1 && activeStages.firstEntry().getKey().name.equals("boosters") &&
                    !remainingStages.isEmpty()) {
                Map.Entry<RocketStage, Double> entry = remainingStages.pollFirstEntry();
                activeStages.put(entry.getKey(), entry.getValue());
            }

            double currentThrust = 0;
            double gravitationalForce = 0;
            double dragForce = 0;
            double currentMass = cargoMass;
            List<Map.Entry<RocketStage, Double>> stagesToRemove = new ArrayList<>();
            for (Map.Entry<RocketStage, Double> currentStage : activeStages.entrySet()) {
                currentThrust += currentStage.getKey().getThrust(fuel, planet.getPressureFromAltitude(altitude));
                currentStage.setValue(currentStage.getValue() - currentStage.getKey().getFuelThroughput());
                currentMass += currentStage.getKey().getMass() + currentStage.getValue();
                if (currentStage.getValue() <= 0) {
                    stagesToRemove.add(currentStage);
                    stageSepAltitudes.add(altitude);
                    stageSepTimes.add((double) time);
                }

            }
            for (Map.Entry<RocketStage, Double> stage : stagesToRemove) {
                activeStages.remove(stage.getKey());
            }

            for (Map.Entry<RocketStage, Double> remainingStage : remainingStages.entrySet()) {
                currentMass += remainingStage.getKey().getMass() + remainingStage.getValue();
            }
            gravitationalForce = GRAVITATIONAL_CONSTANT * (currentMass * planet.getMass() * EARTH_MASS) /
                    (Math.pow((planet.getRadius() * EARTH_RADIUS + altitude), 2));
            double atmosphereDensity = planet.getAtmosphereMolarMass() * planet.getPressureFromAltitude(altitude) /
                    (GAS_CONSTANT * planet.getGroundTemperature()); // this ignores temperature change with altitude,
                                                                    // but calculating that isn't easily possible :(

            // https://en.wikipedia.org/wiki/Drag_equation
            dragForce = 0.5 * atmosphereDensity * speed * speed * dragCoeff * this.getMaxRadius() *
                    this.getMaxRadius() * Math.PI;
            // this doesn't take into account stage separation, but after the first stage separates drag is already
            // fairly miniscule
            dragForce = (dragForce > 10000 ? dragForce : 0); // ignore drag if it's small
            double vertThrust = currentThrust * Math.cos(headingAngle);
            double horiThrust = currentThrust * Math.sin(headingAngle);
            double accel = (vertThrust - gravitationalForce - dragForce) / currentMass;
            double horiAccel = horiThrust / currentMass;
            altitude += speed;
            speed += accel;
            horizontalSpeed += horiAccel;
            headingAngle = Math.asin(
                    horiThrust / Math.sqrt(horiThrust * horiThrust + Math.pow(vertThrust - gravitationalForce, 2)));
            // Gravity turn maneuver (this should consume a little thrust but idc)
            if (headingAngle == 0 && altitude > turnAltitude) {
                headingAngle = Math.PI / 72.0; // 2.5 degrees
            }
            if (altitude < 0) {
                altitude = 0;
                speed = 0;
            }
            time++;
        }
        double finalSpeed = Math.sqrt(speed * speed + horizontalSpeed * horizontalSpeed);
        double success = 0;
        // punish people for too low of an orbit
        double altitudeMult = Math.clamp(Math.pow(altitude / planet.getLowOrbitAltitude() - 0.66, 3) * 30, 0, 1);
        if (horizontalSpeed >= orbitalSpeed) {
            // final speed should be over 7% the orbital speed for maximum success
            success = Math.clamp(Math.sqrt((finalSpeed - orbitalSpeed) / (0.07 * orbitalSpeed)), 0, 1);
        }
        success *= altitudeMult;
        return new SuccessCalculation.AFSStats(success, dryMass, fuelMass,
                (finalSpeed - orbitalSpeed > 0 ? finalSpeed - orbitalSpeed : 0), dragCoeff, stageSepAltitudes,
                stageSepTimes,
                speed, horizontalSpeed);
    }

    @Override
    public boolean isSolidRocket() {
        return solidRocket;
    }
}
