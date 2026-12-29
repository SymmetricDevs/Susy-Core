package supersymmetry.api.unification.material.properties;

import gregtech.api.unification.material.properties.IMaterialProperty;
import gregtech.api.unification.material.properties.MaterialProperties;

public final class EMProperty implements IMaterialProperty {

    private final double reflectedFraction;

    public EMProperty(double reflectedFraction) {
        this.reflectedFraction = reflectedFraction;
    }

    public static EMProperty of(double reflectedFraction) {
        return new EMProperty(reflectedFraction);
    }

    @Override
    public void verifyProperty(MaterialProperties properties) {
        if (reflectedFraction < 0 || reflectedFraction > 1) {
            throw new IllegalStateException("Material " + properties.getMaterial() +
                    " must have a reflection fraction in [0,1] for its EM property!");
        }
    }

    public double getReflectedFraction() {
        return reflectedFraction;
    }
}
