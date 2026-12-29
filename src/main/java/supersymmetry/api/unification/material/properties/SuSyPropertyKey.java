package supersymmetry.api.unification.material.properties;

import gregtech.api.unification.material.properties.PropertyKey;

public class SuSyPropertyKey {

    public static final PropertyKey<EMProperty> ELECTROMAGNETIC = new PropertyKey<>("electromagnetic",
            EMProperty.class);
    public static final PropertyKey<ExplosiveProperty> EXPLOSIVE = new PropertyKey<>("explosive",
            ExplosiveProperty.class);
    public static final PropertyKey<DensityProperty> DENSITY = new PropertyKey<>("density",
            DensityProperty.class);
    public static final PropertyKey<ElasticityProperty> ELASTICITY = new PropertyKey<>("elasticity",
            ElasticityProperty.class);
    public static final PropertyKey<FiberProperty> FIBER = new PropertyKey<>("fiber", FiberProperty.class);
    public static final PropertyKey<MillBallProperty> MILL_BALL = new PropertyKey<>("mill_ball",
            MillBallProperty.class);
    public static final PropertyKey<SolidRocketFuelProperty> SOLID_ROCKET_FUEL = new PropertyKey<>(
            "solid_rocket_fuel", SolidRocketFuelProperty.class);
    public static final PropertyKey<TanklessFluidPipeProperties> TANKLESS_FLUID_PIPE = new PropertyKey<>(
            "tankless_fluid_pipe", TanklessFluidPipeProperties.class);
}
