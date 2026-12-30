package supersymmetry.common.rocketry.spacecraft;

/**
 * Only supplies power in sunlight.
 */
public class SolarPanelInstrument extends SpacecraftInstrument {

    protected SolarPanelInstrument(String name) {
        super(name);
    }

    @Override
    protected double producePower(Spacecraft spacecraft, double seconds) {
        return spacecraft.isSunlit() ? super.producePower(spacecraft, seconds) : 0;
    }
}
