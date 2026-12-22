package supersymmetry.common.warfare.simulations;

import supersymmetry.api.warfare.simulation.PlanetSimulation;

/**
 * Concrete fallback simulation used for dimensions that do not register a specialised simulation
 * type. It provides the standard object/event ticking and persistence behaviour.
 */
public class DefaultPlanetSimulation extends PlanetSimulation {

    public DefaultPlanetSimulation(int dimension) {
        super(dimension);
    }

    public DefaultPlanetSimulation(String name) {
        super(name);
    }
}
