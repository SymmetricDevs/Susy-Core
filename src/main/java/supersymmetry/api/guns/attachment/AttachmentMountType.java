package supersymmetry.api.guns.attachment;

import java.util.EnumSet;
import java.util.Set;

public enum AttachmentMountType {

    /** vintage scope mount */
    SCOPE_MOUNT,
    /** Standard modern rail (Picatinny/RIS) for optics, grips, lasers, bipods. */
    PICATINNY,
    /** Threaded barrel muzzle mount (suppressors, muzzle brakes, compensators). */
    THREADED_MUZZLE,
    /** Shotgun barrel muzzle interface (shotgun chokes). */
    SHOTGUN_MUZZLE,
    /** Modular stock interface (telescopic, folding, precision stocks). */
    MODULAR_STOCK;

    public static AttachmentMountType defaultFor(AttachmentSlot slot) {
        switch (slot) {
            case MUZZLE:
                return THREADED_MUZZLE;
            case STOCK:
                return MODULAR_STOCK;
            case TOP:
            case UNDERSIDE:
            case LATERAL:
            default:
                return PICATINNY;
        }
    }

    public static Set<AttachmentMountType> defaultsFor(AttachmentSlot slot) {
        switch (slot) {
            case TOP:
                return EnumSet.of(SCOPE_MOUNT, PICATINNY);
            case MUZZLE:
                return EnumSet.of(THREADED_MUZZLE);
            case STOCK:
                return EnumSet.of(MODULAR_STOCK);
            case UNDERSIDE:
            case LATERAL:
            default:
                return EnumSet.of(PICATINNY);
        }
    }
}
