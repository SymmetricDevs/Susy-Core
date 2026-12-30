package supersymmetry.common.rocketry.spacecraft;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.google.common.collect.BiMap;
import com.google.common.collect.HashBiMap;

import gregtech.api.util.oreglob.OreGlob;
import gregtech.common.covers.filter.oreglob.impl.OreGlobParser;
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
        // GregTech does this while it loads
        OreGlob.setCompiler((expression, ignoreCase) -> new OreGlobParser(expression, ignoreCase).compile());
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

    /**
     * Can be used once, and takes 5 seconds.
     */
    private static class TestInstrument extends SpacecraftInstrument {

        private double secondsLeft;

        private TestInstrument(String name) {
            super(name);
            addAction("work", ActionKind.SINGLE_USE, (spacecraft, args) -> {
                this.secondsLeft = 5;
                return null;
            });
        }

        @Override
        public boolean isBusy() {
            return this.secondsLeft > 0;
        }

        @Override
        protected void update(Spacecraft spacecraft, double seconds) {
            if (isBusy()) {
                this.secondsLeft -= seconds;
                if (!isBusy()) {
                    spend(spacecraft);
                }
            }
        }
    }

    /** The battery is instrument 0, and the test instrument is number 1. */
    private Spacecraft programmedCraft(ProgramStep... steps) {
        SpacecraftInstrument.register("test", TestInstrument::new);
        Spacecraft craft = craft(false, "battery", "test");
        for (int i = 0; i < steps.length; i++) {
            assertTrue(craft.getProgram().insert(i, steps[i]));
        }
        return craft;
    }

    private static ProgramStep waitFor(int seconds) {
        return ProgramStep.create(ProgramStep.Type.WAIT_TIME).withSeconds(seconds);
    }

    @Test
    void programRunsStepsInOrder() {
        Spacecraft craft = programmedCraft(waitFor(3), ProgramStep.action(1, "work"),
                ProgramStep.create(ProgramStep.Type.WAIT_INSTRUMENT).withInstrument(1),
                ProgramStep.action(0, "disable"), ProgramStep.create(ProgramStep.Type.WAIT_CONFIRMATION));
        SpacecraftProgram program = craft.getProgram();
        run(craft, 2, 0, false);
        assertEquals(0, program.getCurrent());
        run(craft, 2, 0, false);
        assertEquals(2, program.getCurrent());
        assertTrue(craft.getInstrument(1).isBusy());
        run(craft, 4, 0, false);
        assertEquals(2, program.getCurrent());
        run(craft, 2, 0, false);
        assertEquals(4, program.getCurrent());
        assertTrue(craft.getInstrument(1).isSpent());
        assertFalse(craft.getInstrument(0).isEnabled());

        run(craft, 100, 0, false);
        assertFalse(program.isFinished());
        program.skip();
        assertTrue(program.isFinished());
    }

    @Test
    void impossibleStepPausesTheProgram() {
        Spacecraft craft = programmedCraft(ProgramStep.action(1, "work"), waitFor(10), ProgramStep.action(1, "work"),
                ProgramStep.action(0, "disable"));
        run(craft, 30, 0, false);
        SpacecraftProgram program = craft.getProgram();
        assertTrue(program.isPaused());
        assertNotNull(program.getFault());
        assertEquals(2, program.getCurrent());
        assertTrue(craft.getInstrument(0).isEnabled());
        // Once for the failure, and not again every second
        assertEquals(1, craft.takeNotifications().size());

        program.remove(2);
        assertNull(program.getFault());
        program.resume();
        run(craft, 1, 0, false);
        assertTrue(program.isFinished());
        assertFalse(craft.getInstrument(0).isEnabled());
    }

    @Test
    void manualControlPausesTheProgram() {
        Spacecraft craft = programmedCraft(waitFor(10));
        craft.runAction(0, "isEnabled");
        assertFalse(craft.getProgram().isPaused());
        craft.runAction(0, "disable");
        assertTrue(craft.getProgram().isPaused());
        run(craft, 20, 0, false);
        assertFalse(craft.getProgram().isFinished());
    }

    @Test
    void finishedStepsCannotBeEdited() {
        Spacecraft craft = programmedCraft(waitFor(1), waitFor(10), waitFor(20));
        run(craft, 1, 0, false);
        SpacecraftProgram program = craft.getProgram();
        program.remove(0);
        program.swapWithNext(0);
        assertFalse(program.insert(0, waitFor(5)));
        assertEquals(3, program.getSteps().size());
        assertEquals(1, program.getSteps().get(0).getSeconds());
        program.swapWithNext(1);
        assertEquals(20, program.getSteps().get(1).getSeconds());
    }

    @Test
    void findsProblemsInAdvance() {
        SpacecraftProgram program = new SpacecraftProgram();
        program.insert(0, ProgramStep.action(0, "land"));
        program.insert(1, ProgramStep.action(0, "land"));
        program.insert(2, ProgramStep.action(1, "land"));
        program.insert(3, ProgramStep.action(2, "enable"));
        program.insert(4, ProgramStep.create(ProgramStep.Type.TRAVEL).withDestination(DIMENSION));
        program.insert(5, ProgramStep.create(ProgramStep.Type.TRAVEL).withDestination(DIMENSION + 1));
        List<String> instruments = Arrays.asList("lander", "battery");
        assertEquals(new HashSet<>(Arrays.asList(1, 2, 3, 5)),
                program.findProblems(instruments, Collections.emptySet(), DIMENSION, 2).keySet());
        assertEquals(new HashSet<>(Arrays.asList(0, 1, 2, 3)),
                program.findProblems(instruments, Collections.singleton(0), null, 2).keySet());
    }

    @Test
    void programSurvivesSavingAndLoading() {
        CargoFilter filter = CargoFilter.create(CargoFilter.Kind.ITEMS).withItem(4, new ItemStack(Items.APPLE, 5))
                .withBlacklist(true);
        ProgramStep landing = ProgramStep.action(0, "land").withSetting(ActionSetting.LANDING_X, -300)
                .withSetting(ActionSetting.CARGO, filter);
        Spacecraft craft = programmedCraft(waitFor(5), landing);
        run(craft, 3, 0, false);
        NBTTagCompound saved = craft.getProgram().writeToNBT();
        SpacecraftProgram loaded = SpacecraftProgram.fromNBT(saved);
        assertEquals(saved, loaded.writeToNBT());
        ProgramStep loadedLanding = loaded.getSteps().get(1);
        assertEquals(-300, loadedLanding.getSetting(ActionSetting.LANDING_X));
        CargoFilter loadedFilter = (CargoFilter) loadedLanding.getSetting(ActionSetting.CARGO);
        assertFalse(loadedFilter.test(new ItemStack(Items.APPLE)));
        assertTrue(loadedFilter.test(new ItemStack(Items.BREAD)));
    }

    @Test
    void oreDictionaryFilterUsesItsExpression() {
        // GregTech's index of the ore dictionary is empty here, so that items only match as if they had no entries
        CargoFilter filter = CargoFilter.oreDictionary("dust*");
        assertFalse(filter.test(new ItemStack(Items.APPLE)));
        assertTrue(filter.withBlacklist(true).test(new ItemStack(Items.APPLE)));
        assertTrue(CargoFilter.oreDictionary("*").test(new ItemStack(Items.APPLE)));
        assertTrue(CargoFilter.EVERYTHING.test(new ItemStack(Items.APPLE)));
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
