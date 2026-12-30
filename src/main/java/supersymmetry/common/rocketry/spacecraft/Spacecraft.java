package supersymmetry.common.rocketry.spacecraft;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.util.Constants;

import org.jetbrains.annotations.Nullable;

import supersymmetry.api.items.CargoItemStackHandler;
import supersymmetry.api.rocketry.rockets.AbstractRocketBlueprint;
import supersymmetry.api.space.CelestialObject;
import supersymmetry.api.space.Orbit;
import supersymmetry.api.space.Planetoid;
import supersymmetry.api.space.dimension.WorldProviderSpace;
import supersymmetry.api.warfare.ownership.IOwned;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.common.rocketry.components.ComponentSpacecraft;

/**
 * A spacecraft in orbit. This is the authoritative state, kept by the {@link SpacecraftRegistry} whether or not any
 * part of the world is loaded around it.
 * <p>
 * Energy is in joules, power in watts, mass in kilograms and temperature in kelvins.
 */
public class Spacecraft implements IOwned {

    /** Drawn by the guidance computer, matching {@link ComponentSpacecraft}. */
    private static final double GUIDANCE_POWER = 250;
    /** Only one life support system runs at a time, also matching {@link ComponentSpacecraft}. */
    private static final double LIFE_SUPPORT_POWER = 1500;
    /** 10 kWh, which is reasonable for a battery of 100 kg. */
    private static final double BATTERY_CAPACITY = 3.6e7;
    /** A dormant spacecraft waits for this much of its capacity to charge before it starts back up. */
    private static final double WAKE_CHARGE = 0.1;
    /** Of a fuel tank and an oxidizer tank together, from the masses of their blocks. */
    private static final double PROPELLANT_PER_TANK_PAIR = 890 + 1430;

    /** Of the capsule that rockets without a proper spacecraft are assumed to carry. */
    private static final double CAPSULE_MASS = 1000;
    private static final double CAPSULE_RADIUS = 1.5;

    /** See {@link SpacecraftProgram#getTravelCost}. */
    // TODO: derive this from the rocket's tier instead of assuming everything is a Soyuz
    public static final int DEFAULT_TRAVEL_BUDGET = 2;
    /** For each point of the travel budget, in seconds. */
    private static final double TRAVEL_TIME = 120;

    private static final double STEFAN_BOLTZMANN = 5.670374e-8;
    /** At a distance of 1 AU, in W/m^2. */
    private static final double SOLAR_CONSTANT = 1361;
    /** Of both absorbing sunlight and emitting heat. */
    private static final double EMISSIVITY = 0.2;
    /** Of aluminium, in J/(kg K). */
    private static final double SPECIFIC_HEAT = 900;
    private static final double INITIAL_TEMPERATURE = 293;

    private final UUID id;
    private String name = "";
    private Ownership ownership = Ownership.NONE;
    /** The dimension of the orbited body's surface, which is what identifies it. */
    private int bodyDimension;
    private Orbit orbit;

    private double mass;
    private double radius;
    private boolean hasLifeSupport;
    private final List<SpacecraftInstrument> instruments = new ArrayList<>();
    private final Set<UUID> crew = new LinkedHashSet<>();
    private final CargoItemStackHandler cargo = new CargoItemStackHandler(0, 0);
    private double collectionEfficiency;
    private int travelBudget = DEFAULT_TRAVEL_BUDGET;
    private SpacecraftProgram program = new SpacecraftProgram();

    private double energy;
    private double propellant;
    private double temperature = INITIAL_TEMPERATURE;
    private boolean dormant;
    private boolean lifeSupportActive;
    private boolean sunlit = true;

    /** Not saved, since these are sent right after every update. */
    private final List<ITextComponent> notifications = new ArrayList<>();
    private boolean deorbited;

    private Spacecraft(UUID id) {
        this.id = id;
    }

    /**
     * Creates a spacecraft from the spacecraft components of a rocket, fully charged and fuelled.
     */
    public static Spacecraft fromBlueprint(AbstractRocketBlueprint blueprint, String name, Ownership ownership,
                                           Planetoid body, Orbit orbit) {
        List<ComponentSpacecraft> components = blueprint.getSpacecrafts();
        Spacecraft spacecraft = new Spacecraft(UUID.randomUUID());
        spacecraft.name = name;
        spacecraft.ownership = ownership;
        spacecraft.setOrbit(body, orbit);
        for (ComponentSpacecraft component : components) {
            spacecraft.mass += component.getMass();
            spacecraft.radius = Math.max(spacecraft.radius, component.getRadius());
            spacecraft.hasLifeSupport |= component.hasAir;
        }
        if (components.isEmpty()) {
            spacecraft.mass = CAPSULE_MASS;
            spacecraft.radius = CAPSULE_RADIUS;
            spacecraft.hasLifeSupport = true;
        }
        for (String instrument : SpacecraftInstrument.listNames(blueprint)) {
            spacecraft.instruments.add(SpacecraftInstrument.create(instrument));
        }
        // This is for all arms together, but they are used one by one
        spacecraft.collectionEfficiency = blueprint.getCollectionEfficiency() /
                Math.max(1, spacecraft.countInstruments("arm"));
        spacecraft.cargo.deserializeNBT(
                new CargoItemStackHandler((int) blueprint.getCargoVolume(), Integer.MAX_VALUE).serializeNBT());
        spacecraft.energy = spacecraft.getEnergyCapacity();
        spacecraft.propellant = spacecraft.getPropellantCapacity();
        return spacecraft;
    }

    /**
     * Advances the spacecraft.
     *
     * @param seconds
     *                   how long it has been since the last update
     * @param worldTime
     *                   the time in the overworld, which all celestial bodies follow
     * @param crewOnline
     *                   whether any of the crew is online. Life support pauses if not.
     */
    public void update(double seconds, double worldTime, boolean crewOnline) {
        this.sunlit = computeSunlit(worldTime);

        double produced = 0;
        double consumed = GUIDANCE_POWER;
        for (SpacecraftInstrument instrument : this.instruments) {
            if (instrument.isEnabled() && !instrument.isSpent()) {
                produced += instrument.producePower(this, seconds);
                consumed += instrument.getPowerConsumed();
            }
        }
        boolean needsLifeSupport = this.hasLifeSupport && crewOnline;
        if (needsLifeSupport) {
            consumed += LIFE_SUPPORT_POWER;
        }

        if (this.dormant) {
            this.energy = Math.min(getEnergyCapacity(), this.energy + produced * seconds);
            this.dormant = this.energy < getEnergyCapacity() * WAKE_CHARGE || !canPower(produced, consumed, seconds);
        } else if (canPower(produced, consumed, seconds)) {
            this.energy = Math.min(getEnergyCapacity(), this.energy + (produced - consumed) * seconds);
        } else {
            this.energy = 0;
            this.dormant = true;
            notifyPlayers(new TextComponentTranslation("susy.spacecraft.notify.dormant"));
        }

        this.lifeSupportActive = needsLifeSupport && !this.dormant;
        // Nearly everything that instruments draw ends up as heat
        updateTemperature(seconds, worldTime, this.dormant ? 0 : consumed);

        if (!this.dormant) {
            for (SpacecraftInstrument instrument : this.instruments) {
                if (instrument.isEnabled() && !instrument.isSpent()) {
                    instrument.update(this, seconds);
                }
            }
            this.program.update(this, seconds);
        }
    }

    private boolean canPower(double produced, double consumed, double seconds) {
        return this.energy + (produced - consumed) * seconds >= 0;
    }

    /**
     * Treats the spacecraft as a sphere that heats up in sunlight and radiates in every direction.
     */
    private void updateTemperature(double seconds, double worldTime, double internalHeat) {
        double crossSection = Math.PI * this.radius * this.radius;
        double heat = internalHeat - EMISSIVITY * STEFAN_BOLTZMANN * 4 * crossSection * Math.pow(this.temperature, 4);
        Vec3d toSun = getVectorToSun(worldTime);
        if (this.sunlit && toSun != null) {
            heat += EMISSIVITY * SOLAR_CONSTANT / toSun.lengthSquared() * crossSection;
        }
        this.temperature = Math.max(0, this.temperature + heat * seconds / (this.mass * SPECIFIC_HEAT));
    }

    /**
     * @return where the sun is relative to the orbited body, in AU. Null if there is none.
     */
    private @Nullable Vec3d getVectorToSun(double worldTime) {
        Planetoid body = getBody();
        CelestialObject sun = body == null ? null : body.findPrimaryStar();
        return sun == null ? null : Orbit.computeAbsolutePosition(sun, worldTime)
                .subtract(Orbit.computeAbsolutePosition(body, worldTime));
    }

    /**
     * @return whether the orbited body is not blocking the sun
     */
    private boolean computeSunlit(double worldTime) {
        Vec3d toSun = getVectorToSun(worldTime);
        if (toSun == null) {
            return false;
        }
        Vec3d position = this.orbit.computeRelativePosition(worldTime);
        double towardsSun = position.dotProduct(Orbit.normalizeSafe(toSun));
        if (towardsSun >= 0) {
            return true;
        }
        double shadowRadius = getBody().getRadius() * Orbit.EARTH_RADIUS_AU;
        return position.lengthSquared() - towardsSun * towardsSun > shadowRadius * shadowRadius;
    }

    public UUID getId() {
        return this.id;
    }

    public String getName() {
        return this.name;
    }

    @Override
    public Ownership getOwnership() {
        return this.ownership;
    }

    /**
     * @return the body being orbited, or null if it no longer exists
     */
    public @Nullable Planetoid getBody() {
        return Planetoid.fromDimension(this.bodyDimension);
    }

    public Orbit getOrbit() {
        return this.orbit;
    }

    public void setOrbit(Planetoid body, Orbit orbit) {
        this.bodyDimension = body.getDimension();
        this.orbit = orbit;
    }

    public List<SpacecraftInstrument> getInstruments() {
        return Collections.unmodifiableList(this.instruments);
    }

    public List<String> getInstrumentNames() {
        return this.instruments.stream().map(SpacecraftInstrument::getName).collect(Collectors.toList());
    }

    /**
     * @throws SpacecraftException
     *                             if there is no such instrument
     */
    public SpacecraftInstrument getInstrument(int index) {
        if (index < 0 || index >= this.instruments.size()) {
            throw new SpacecraftException("no_instrument");
        }
        return this.instruments.get(index);
    }

    /**
     * Runs one of an instrument's actions. Every way of controlling a spacecraft by hand should go through here.
     * Doing so pauses the program, unless the action only reads something.
     *
     * @throws SpacecraftException
     *                             if this is not possible
     */
    public @Nullable Object runAction(int instrumentIndex, String actionName, Object... args) {
        SpacecraftInstrument instrument = getInstrument(instrumentIndex);
        if (this.dormant) {
            throw new SpacecraftException("dormant");
        }
        Object result = instrument.run(this, actionName, args);
        if (instrument.getActions().get(actionName).kind() != SpacecraftInstrument.ActionKind.QUERY &&
                !this.program.isFinished()) {
            this.program.pause();
        }
        return result;
    }

    /**
     * Runs the action of a program's step, without pausing the program.
     */
    void runStep(ProgramStep step) {
        SpacecraftInstrument instrument = getInstrument(step.getInstrument());
        SpacecraftInstrument.Action action = instrument.getActions().get(step.getAction());
        instrument.run(this, step.getAction(),
                action == null ? new Object[0] : action.settings().stream().map(step::getSetting).toArray());
    }

    public SpacecraftProgram getProgram() {
        return this.program;
    }

    public void setProgram(SpacecraftProgram program) {
        this.program = program;
    }

    /**
     * Travels to the orbit of another body.
     *
     * @param elapsed
     *                how long the spacecraft has been travelling already
     * @return whether it is there
     */
    boolean travel(int destination, double elapsed) {
        if (destination == this.bodyDimension) {
            return true;
        }
        Planetoid body = Planetoid.fromDimension(destination);
        Integer orbitDimension = WorldProviderSpace.getOrbitDimension(destination);
        if (body == null || orbitDimension == null) {
            throw new SpacecraftException("no_orbit");
        }
        int cost = SpacecraftProgram.getTravelCost(this.bodyDimension, destination);
        if (cost > this.travelBudget) {
            throw new SpacecraftException("too_far");
        }
        if (elapsed < cost * TRAVEL_TIME) {
            return false;
        }
        this.travelBudget -= cost;
        setOrbit(body, WorldProviderSpace.get(orbitDimension).orbit);
        return true;
    }

    public int getTravelBudget() {
        return this.travelBudget;
    }

    /**
     * Lets the spacecraft burn up, which makes the registry forget about it.
     */
    void deorbit() {
        if (!this.crew.isEmpty()) {
            throw new SpacecraftException("crew_aboard");
        }
        this.deorbited = true;
    }

    public boolean isDeorbited() {
        return this.deorbited;
    }

    void removeMass(double removed) {
        // The rest of the hull must weigh something, or it would heat up infinitely fast
        this.mass = Math.max(100, this.mass - removed);
    }

    /**
     * @param text
     *             what the crew and owner should be told
     */
    public void notifyPlayers(ITextComponent text) {
        this.notifications.add(new TextComponentTranslation("susy.spacecraft.notify", this.name, text));
    }

    List<ITextComponent> takeNotifications() {
        List<ITextComponent> taken = new ArrayList<>(this.notifications);
        this.notifications.clear();
        return taken;
    }

    public Set<UUID> getCrew() {
        return Collections.unmodifiableSet(this.crew);
    }

    public void addCrew(UUID player) {
        this.crew.add(player);
    }

    public void removeCrew(UUID player) {
        this.crew.remove(player);
    }

    public CargoItemStackHandler getCargo() {
        return this.cargo;
    }

    /**
     * @return what a single arm collects, as a factor of what there is
     */
    public double getCollectionEfficiency() {
        return this.collectionEfficiency;
    }

    public double getEnergy() {
        return this.energy;
    }

    public double getEnergyCapacity() {
        return countInstruments("battery") * BATTERY_CAPACITY;
    }

    public double getPropellant() {
        return this.propellant;
    }

    public double getPropellantCapacity() {
        return Math.min(countInstruments("fuel_tank"), countInstruments("oxidizer_tank")) * PROPELLANT_PER_TANK_PAIR;
    }

    private long countInstruments(String instrumentName) {
        return this.instruments.stream()
                .filter(instrument -> instrument.getName().equals(instrumentName) && !instrument.isSpent()).count();
    }

    public double getTemperature() {
        return this.temperature;
    }

    /**
     * @return whether the spacecraft ran out of energy, and has shut everything down until it can recharge
     */
    public boolean isDormant() {
        return this.dormant;
    }

    public boolean hasLifeSupport() {
        return this.hasLifeSupport;
    }

    /**
     * @return whether the crew can currently breathe
     */
    public boolean isLifeSupportActive() {
        return this.lifeSupportActive;
    }

    public boolean isSunlit() {
        return this.sunlit;
    }

    public NBTTagCompound writeToNBT() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setUniqueId("id", this.id);
        tag.setString("name", this.name);
        Ownership.writeToNBT(this.ownership, tag, "ownership");
        tag.setInteger("body", this.bodyDimension);
        tag.setTag("orbit", this.orbit.writeToNBT());

        tag.setDouble("mass", this.mass);
        tag.setDouble("radius", this.radius);
        tag.setBoolean("hasLifeSupport", this.hasLifeSupport);
        NBTTagList instrumentList = new NBTTagList();
        for (SpacecraftInstrument instrument : this.instruments) {
            instrumentList.appendTag(instrument.writeToNBT());
        }
        tag.setTag("instruments", instrumentList);
        NBTTagList crewList = new NBTTagList();
        for (UUID player : this.crew) {
            NBTTagCompound playerTag = new NBTTagCompound();
            playerTag.setUniqueId("id", player);
            crewList.appendTag(playerTag);
        }
        tag.setTag("crew", crewList);
        tag.setTag("cargo", this.cargo.serializeNBT());
        tag.setDouble("collectionEfficiency", this.collectionEfficiency);
        tag.setInteger("travelBudget", this.travelBudget);
        tag.setTag("program", this.program.writeToNBT());

        tag.setDouble("energy", this.energy);
        tag.setDouble("propellant", this.propellant);
        tag.setDouble("temperature", this.temperature);
        tag.setBoolean("dormant", this.dormant);
        tag.setBoolean("lifeSupportActive", this.lifeSupportActive);
        tag.setBoolean("sunlit", this.sunlit);
        return tag;
    }

    public static Spacecraft fromNBT(NBTTagCompound tag) {
        Spacecraft spacecraft = new Spacecraft(tag.getUniqueId("id"));
        spacecraft.name = tag.getString("name");
        spacecraft.ownership = Ownership.readFromNBT(tag, "ownership");
        spacecraft.bodyDimension = tag.getInteger("body");
        spacecraft.orbit = Orbit.fromNBT(tag.getCompoundTag("orbit"));

        spacecraft.mass = tag.getDouble("mass");
        spacecraft.radius = tag.getDouble("radius");
        spacecraft.hasLifeSupport = tag.getBoolean("hasLifeSupport");
        NBTTagList instrumentList = tag.getTagList("instruments", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < instrumentList.tagCount(); i++) {
            spacecraft.instruments.add(SpacecraftInstrument.fromNBT(instrumentList.getCompoundTagAt(i)));
        }
        NBTTagList crewList = tag.getTagList("crew", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < crewList.tagCount(); i++) {
            spacecraft.crew.add(crewList.getCompoundTagAt(i).getUniqueId("id"));
        }
        spacecraft.cargo.deserializeNBT(tag.getCompoundTag("cargo"));
        spacecraft.collectionEfficiency = tag.getDouble("collectionEfficiency");
        spacecraft.travelBudget = tag.getInteger("travelBudget");
        spacecraft.program = SpacecraftProgram.fromNBT(tag.getCompoundTag("program"));

        spacecraft.energy = tag.getDouble("energy");
        spacecraft.propellant = tag.getDouble("propellant");
        spacecraft.temperature = tag.getDouble("temperature");
        spacecraft.dormant = tag.getBoolean("dormant");
        spacecraft.lifeSupportActive = tag.getBoolean("lifeSupportActive");
        spacecraft.sunlit = tag.getBoolean("sunlit");
        return spacecraft;
    }
}
