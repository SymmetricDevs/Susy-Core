package supersymmetry.common.rocketry.spacecraft;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Collections;
import java.util.UUID;

import net.minecraft.init.Bootstrap;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;

import supersymmetry.api.rocketry.rockets.RocketStage;
import supersymmetry.api.space.*;
import supersymmetry.api.warfare.ownership.Ownership;
import supersymmetry.common.rocketry.components.ComponentSpacecraft;
import supersymmetry.common.rocketry.rockets.SimpleStagedRocketBlueprint;

class SpacecraftTest {

    private static final int DIMENSION = 12345;
    private static final long PERIOD = 110_400;

    private BiMap<Planetoid, Integer> savedPlanets;
    private Planetoid planet;

    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @BeforeEach
    void createPlanet() {
        savedPlanets = HashBiMap.create(Planetoid.PLANETOIDS);
        StarSystem system = new StarSystem("system", 1, 0, 0, 0, 0, null);
        Star sun = new Star("sun", 1, 0, 0, 0, 0, system, StarType.G);
        planet = new Planetoid("planet", 1, 0, 0, 0, 0, sun, PlanetType.TERRESTRIAL).setDimension(DIMENSION);
        // Far enough along the X axis that the sun is always towards negative X
        CelestialOrbitRegistry.register(planet, new Orbit(1, 0, 0, 0, 0, 0, 0, Long.MAX_VALUE));
    }

    @AfterEach
    void restorePlanets() {
        Planetoid.PLANETOIDS.clear();
        Planetoid.PLANETOIDS.putAll(savedPlanets);
    }

    private Spacecraft craft(boolean lifeSupport, String... instruments) {
        ComponentSpacecraft component = new ComponentSpacecraft() {

            {
                this.mass = 5000;
                this.radius = 3;
            }
        };
        component.volume = 2;
        component.hasAir = lifeSupport;
        for (String instrument : instruments) {
            component.instruments.merge(instrument, 1, Integer::sum);
        }
        RocketStage stage = new RocketStage();
        stage.components.put("spacecraft", Collections.singletonList(component));
        SimpleStagedRocketBlueprint blueprint = new SimpleStagedRocketBlueprint("test",
                new ResourceLocation("susy", "test"));
        blueprint.setStages(Collections.singletonList(stage));
        return Spacecraft.fromBlueprint(blueprint, "Test", Ownership.player(UUID.randomUUID()), planet,
                new Orbit(0.00007, 0, 0, 0, 0, 0, 0, PERIOD));
    }

    private static void run(Spacecraft craft, int seconds, double worldTime, boolean crewOnline) {
        for (int i = 0; i < seconds; i++) {
            craft.update(1, worldTime, crewOnline);
        }
    }

    @Test
    void isOnlyShadowedBehindThePlanet() {
        Spacecraft craft = craft(false);
        craft.update(1, 0, false);
        assertFalse(craft.isSunlit());
        craft.update(1, PERIOD / 4.0, false);
        assertTrue(craft.isSunlit());
        craft.update(1, PERIOD / 2.0, false);
        assertTrue(craft.isSunlit());
    }

    @Test
    void solarPanelsOnlyChargeInSunlight() {
        Spacecraft craft = craft(false, "solar_panel", "battery");
        double full = craft.getEnergy();
        run(craft, 100, 0, false);
        assertEquals(full - 250 * 100, craft.getEnergy(), 1e-3);
        run(craft, 50, PERIOD / 2.0, false);
        assertEquals(full - 250 * 50, craft.getEnergy(), 1e-3);
    }

    @Test
    void goesDormantAndRecovers() {
        // 5 hours of darkness are enough to run out of 10 kWh with 2250 W
        Spacecraft craft = craft(false, "solar_panel", "battery", "arm", "arm");
        run(craft, 5 * 3600, 0, false);
        assertTrue(craft.isDormant());
        assertEquals(0, craft.getEnergy());
        assertThrows(IllegalArgumentException.class, () -> craft.runAction(0, "disable"));

        run(craft, 3600, PERIOD / 2.0, false);
        assertTrue(craft.isDormant());
        run(craft, 3601, PERIOD / 2.0, false);
        assertFalse(craft.isDormant());
    }

    @Test
    void lifeSupportPausesWhileTheCrewIsOffline() {
        Spacecraft craft = craft(true, "battery");
        double full = craft.getEnergy();
        run(craft, 10, 0, false);
        assertFalse(craft.isLifeSupportActive());
        assertEquals(full - 250 * 10, craft.getEnergy(), 1e-3);
        run(craft, 10, 0, true);
        assertTrue(craft.isLifeSupportActive());
        assertEquals(full - 250 * 20 - 1500 * 10, craft.getEnergy(), 1e-3);

        Spacecraft dead = craft(true);
        dead.update(1, 0, true);
        assertTrue(dead.isDormant());
        assertFalse(dead.isLifeSupportActive());
    }

    @Test
    void temperatureStaysReasonable() {
        Spacecraft craft = craft(false, "nuclear_reactor", "battery", "sensors");
        for (int second = 0; second < 3 * PERIOD / 20; second++) {
            craft.update(1, second * 20, false);
            assertTrue(craft.getTemperature() > 150 && craft.getTemperature() < 350,
                    "was " + craft.getTemperature());
        }
    }

    @Test
    void survivesSavingAndLoading() {
        Spacecraft craft = craft(true, "solar_panel", "battery", "fuel_cell", "fuel_tank", "oxidizer_tank", "arm",
                "removed_in_an_update");
        craft.addCrew(UUID.randomUUID());
        craft.runAction(0, "disable");
        run(craft, 100, 0, true);

        NBTTagCompound saved = craft.writeToNBT();
        Spacecraft loaded = Spacecraft.fromNBT(saved);
        assertEquals(saved, loaded.writeToNBT());
        assertEquals(planet, loaded.getBody());
        assertEquals(craft.getOwnership(), loaded.getOwnership());
        assertEquals(craft.getCrew(), loaded.getCrew());
        assertFalse(loaded.getInstruments().get(0).isEnabled());
        assertEquals(32, loaded.getCargo().getMaxVolume());

        run(craft, 100, 0, true);
        run(loaded, 100, 0, true);
        assertEquals(craft.writeToNBT(), loaded.writeToNBT());
    }
}
