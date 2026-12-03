package supersymmetry.api.metatileentity;

public interface IAimable {

    float getAimYaw();

    float getAimPitch();

    default boolean isAimingEnabled() {
        return true;
    }

    default String getYawBoneName() {
        return "turret";
    }

    default String getPitchBoneName() {
        return "gun";
    }
}
