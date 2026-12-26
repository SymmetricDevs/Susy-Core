package supersymmetry.api.metatileentity;

public interface IAimable {

    float getAimYaw();

    float getAimPitch();

    default float getPreviousAimYaw() {
        return getAimYaw();
    }

    default float getPreviousAimPitch() {
        return getAimPitch();
    }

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
