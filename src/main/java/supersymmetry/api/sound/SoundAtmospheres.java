package supersymmetry.api.sound;

import static supersymmetry.api.rocketry.NozzleFlow.GAS_CONSTANT;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import supersymmetry.api.space.Planetoid;

/**
 * Resolves and caches the sound propagation atmosphere for a dimension.
 * Planet definitions are static, so each dimension is calculated once. Unknown dimensions fall back
 * to an Earth-like atmosphere. A planet with a non-positive surface pressure is treated as vacuum
 * and therefore silent.
 */
public final class SoundAtmospheres {

    // Earth constants used when a planet is missing atmosphere values or no planet exists
    private static final double EARTH_SURFACE_PRESSURE = 101325.0D;
    private static final double EARTH_MOLAR_MASS = 0.02896968D;
    private static final double EARTH_GROUND_TEMPERATURE = 288.15D;
    private static final double EARTH_SPECIFIC_HEAT = 1004.68506D;
    private static final double EARTH_SPEED_OF_SOUND = 340.3D;

    /**
     * High-frequency absorption at Earth density, in inverse meters. Raise this to muffle distant
     * sounds faster, lower it to keep them clearer. Tune in game.
     */
    public static final double BASE_HIGH_FREQUENCY_ABSORPTION = 0.0015D;

    private static final double EARTH_DENSITY = EARTH_SURFACE_PRESSURE * EARTH_MOLAR_MASS /
            (GAS_CONSTANT * EARTH_GROUND_TEMPERATURE);
    private static final SoundAtmosphere EARTH_LIKE = createAtmosphere(
            EARTH_SURFACE_PRESSURE,
            EARTH_MOLAR_MASS,
            EARTH_GROUND_TEMPERATURE,
            EARTH_SPECIFIC_HEAT);

    private static final Map<Integer, SoundAtmosphere> CACHE = new ConcurrentHashMap<>();

    private SoundAtmospheres() {}

    public static SoundAtmosphere get(int dimension) {
        return CACHE.computeIfAbsent(dimension, SoundAtmospheres::resolve);
    }

    public static void init() {
        CACHE.clear();
        for (int dimension : Planetoid.PLANETOIDS.values()) {
            get(dimension);
        }
    }

    static SoundAtmosphere resolve(int dimension) {
        Planetoid planet = Planetoid.PLANETOIDS.inverse().get(dimension);
        return planet == null ? EARTH_LIKE : resolve(planet);
    }

    private static SoundAtmosphere resolve(Planetoid planet) {
        double pressure = planet.getSurfacePressure();
        if (!isPositiveFinite(pressure)) {
            return SoundAtmosphere.SILENT;
        }

        double molarMass = positiveOrEarth(planet.getAtmosphereMolarMass(), EARTH_MOLAR_MASS);
        double temperature = positiveOrEarth(planet.getGroundTemperature(), EARTH_GROUND_TEMPERATURE);
        double specificHeat = positiveOrEarth(planet.getAtmosphereSpecificHeat(), EARTH_SPECIFIC_HEAT);
        return createAtmosphere(pressure, molarMass, temperature, specificHeat);
    }

    private static SoundAtmosphere createAtmosphere(double pressure, double molarMass, double temperature,
                                                    double specificHeat) {
        double speedOfSound = speedOfSound(molarMass, temperature, specificHeat);
        if (!isPositiveFinite(speedOfSound)) {
            speedOfSound = EARTH_SPEED_OF_SOUND;
        }

        double density = pressure * molarMass / (GAS_CONSTANT * temperature);
        double densityRatio = isPositiveFinite(density) ? density / EARTH_DENSITY : 1.0D;
        double absorption = BASE_HIGH_FREQUENCY_ABSORPTION * densityRatio;
        if (!Double.isFinite(absorption) || absorption < 0.0D) {
            absorption = BASE_HIGH_FREQUENCY_ABSORPTION;
        }

        return new SoundAtmosphere(false, speedOfSound, absorption);
    }

    private static double speedOfSound(double molarMass, double temperature, double specificHeat) {
        double specificGasConstant = GAS_CONSTANT / molarMass;
        double constantVolumeHeat = specificHeat - specificGasConstant;
        if (!isPositiveFinite(constantVolumeHeat)) {
            return Double.NaN;
        }

        double heatCapacityRatio = specificHeat / constantVolumeHeat;
        return Math.sqrt(heatCapacityRatio * specificGasConstant * temperature);
    }

    private static double positiveOrEarth(double value, double fallback) {
        return isPositiveFinite(value) ? value : fallback;
    }

    private static boolean isPositiveFinite(double value) {
        return Double.isFinite(value) && value > 0.0D;
    }

    static void clearCache() {
        CACHE.clear();
    }
}
