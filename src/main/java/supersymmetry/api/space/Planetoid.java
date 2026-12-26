package supersymmetry.api.space;

import static java.lang.Math.sqrt;
import static supersymmetry.api.rocketry.NozzleFlow.GAS_CONSTANT;

import java.util.Objects;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.jetbrains.annotations.Nullable;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;

import dev.tianmi.sussypatches.common.helper.DimDisplayRegistry;
import supersymmetry.SuSyValues;

public class Planetoid extends CelestialObject {

    private PlanetType planetType;
    private int dimension;
    private PlanetGrowthPolicy growthPolicy = PlanetGrowthPolicy.UNRESTRICTED;
    /** Ambient pressure at the surface, in Pa. Zero, an airless body, unless said otherwise. */
    private double surfacePressure;
    private double atmosphereMolarMass;
    private double groundTemperature;
    private double atmosphereSpecificHeat;
    private double surfaceViscosity;
    /// the altitude where a body is considered to have reached orbit (if it has sufficient speed)
    private double lowOrbitAltitude;
    private double rotationPeriod;
    public static BiMap<Planetoid, Integer> PLANETOIDS = HashBiMap.create();

    public static Planetoid getPlanetFromItem(ItemStack item) {
        for (Planetoid planet : PLANETOIDS.keySet()) {
            if (item.isItemEqual(planet.getDisplayItem())) {
                return planet;
            }
        }
        return null;
    }

    public Planetoid(String translationKey, double mass, double posT, double posX, double posY, double posZ,
                     @Nullable CelestialObject parentBody, PlanetType planetType) {
        super(translationKey, posT, posX, posY, posZ, mass, CelestialBodyType.PLANETOID, parentBody);
        this.planetType = planetType;
    }

    public PlanetType getPlanetType() {
        return planetType;
    }

    public void setPlanetType(PlanetType planetType) {
        this.planetType = planetType;
    }

    public Planetoid setDimension(int dimension) {
        this.dimension = dimension;
        // forcePut replaces any existing key→value or value→key mapping
        // instead of throwing when the value (dim id) is already present
        PLANETOIDS.forcePut(this, dimension);
        return this;
    }

    public int getDimension() {
        return dimension;
    }

    public PlanetGrowthPolicy getGrowthPolicy() {
        return growthPolicy;
    }

    public Planetoid setGrowthPolicy(PlanetGrowthPolicy growthPolicy) {
        this.growthPolicy = Objects.requireNonNull(growthPolicy, "growthPolicy");
        return this;
    }

    /**
     * Sets a planetoid's atmospheric properties.
     * @param surfacePressure in Pa
     * @param atmosphereMolarMass in kg/mol
     * @param groundTemperature in K
     * @param atmosphereSpecificHeat in J/kg*K
     * @param surfaceViscosity in Pa*s
     * @return
     */
    public Planetoid setAtmosphereStats(double surfacePressure, double atmosphereMolarMass,
                                        double groundTemperature, double atmosphereSpecificHeat, double surfaceViscosity) {
        this.surfacePressure = surfacePressure;
        this.atmosphereMolarMass = atmosphereMolarMass;
        this.groundTemperature = groundTemperature;
        this.atmosphereSpecificHeat = atmosphereSpecificHeat;
        this.surfaceViscosity = surfaceViscosity
        return this;
    }

    // this can't easily be derived, since different bodies have different quirks (Earth has the atmosphere
    // which makes low orbits decay, Moon has mass concentrations that make low orbits unstable, etc.)
    public Planetoid setLowOrbitAltitude(double altitude) {
        this.lowOrbitAltitude = altitude;
        return this;
    }

    public Planetoid setRotationPeriod(double rotationPeriod) {
        this.rotationPeriod = rotationPeriod;
        return this;
    }

    public double getSurfacePressure() {
        return surfacePressure;
    }

    public double getAtmosphereMolarMass() {
        return atmosphereMolarMass;
    }

    public double getGroundTemperature() {
        return groundTemperature;
    }

    public double getAtmosphereSpecificHeat() {
        return atmosphereSpecificHeat;
    }

    public double getSurfaceViscosity() { return surfaceViscosity; }

    public double getLowOrbitAltitude() {
        return lowOrbitAltitude;
    }

    public double getRotationPeriod() {
        return rotationPeriod;
    }

    public double getAdiabaticIndex() {
        return this.getAtmosphereSpecificHeat() / (this.getAtmosphereSpecificHeat() - (GAS_CONSTANT / this.getAtmosphereMolarMass()));
    }

    /**
     * Returns the surface atmospheric density in kg/m^3
     * @return
     */
    public double getSurfaceAtmosphereDensity() {
        return this.getSurfacePressure() * this.getAtmosphereMolarMass() / (GAS_CONSTANT * getGroundTemperature())
    }

    /**
     * Calculates the speed of sound at the surface of the planetoid assuming an ideal gas.
     * @return
     */
    public double getSurfaceSpeedOfSound() {
        return sqrt(this.getAdiabaticIndex() * (GAS_CONSTANT / this.getAtmosphereMolarMass()) * this.groundTemperature);
    }

    public ItemStack getDisplayItem() {
        if (DimDisplayRegistry.getDisplayItem(this.dimension).isEmpty()) {
            return new ItemStack(Item.getItemById(this.dimension + 1));
        }
        return DimDisplayRegistry.getDisplayItem(this.dimension);
    }

    public double getPressureFromAltitude(double altitude) {
        if (this.surfacePressure == 0) {
            return 0;
        }
        // https://en.wikipedia.org/wiki/Atmospheric_pressure#Altitude_variation
        // FIXME: figure out whether this is correct for Mars/Venus/etc
        double pressure = this.getSurfacePressure() * Math.pow(1 + (SuSyValues.G0 * altitude) /
                (this.getAtmosphereSpecificHeat() * this.getGroundTemperature()),
                -this.getAtmosphereSpecificHeat() * this.getAtmosphereMolarMass() / GAS_CONSTANT);
        return (pressure > 1000 ? pressure : 0); // the formula doesn't work well for higher altitudes,
    }                                            // but pressure there is negligible anyway
}
