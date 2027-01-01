package supersymmetry.api.metatileentity.multiblock;

import net.minecraft.util.EnumFacing;

import gregtech.api.util.RelativeDirection;

// World directions of a FactoryBlockPattern.start() pattern's axes for an unflipped controller.
// RelativeDirection.LEFT is mirrored for a DOWN-facing controller, so column() handles that case.
public final class PatternAxes {

    private PatternAxes() {}

    // Direction the column (char) index increases
    public static EnumFacing column(EnumFacing frontFacing, EnumFacing upwardsFacing) {
        if (frontFacing == EnumFacing.DOWN) {
            return upwardsFacing.rotateYCCW();
        }
        return RelativeDirection.LEFT.getRelativeFacing(frontFacing, upwardsFacing, false);
    }

    // Direction the row (string) index increases
    public static EnumFacing row(EnumFacing frontFacing, EnumFacing upwardsFacing) {
        return RelativeDirection.UP.getRelativeFacing(frontFacing, upwardsFacing, false);
    }
}
