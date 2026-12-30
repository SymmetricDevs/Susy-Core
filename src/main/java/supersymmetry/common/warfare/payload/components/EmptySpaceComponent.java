package supersymmetry.common.warfare.payload.components;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.jspecify.annotations.Nullable;

import supersymmetry.api.warfare.payload.PayloadComponent;
import supersymmetry.api.warfare.payload.PayloadEnvelope;
import supersymmetry.api.warfare.payload.PayloadValidationContext;
import supersymmetry.api.warfare.payload.VolumeSpec;

/**
 * An empty design slot represented as a payload component.
 * <p>
 * The component occupies one fifth of the selected envelope's cavity volume, contributes no mass,
 * and consumes no items. It is a structural marker for an empty cavity so the assembled payload
 * can keep all five design slots in order.
 */
public final class EmptySpaceComponent extends PayloadComponent {

    /** Diagnostic code for an empty-space component that does not use the fixed cavity fraction. */
    public static final String DIAGNOSTIC_INVALID_SIZING = "invalid_empty_space_sizing";

    private static final double FRACTION_TOLERANCE = 1.0E-9D;

    EmptySpaceComponent(EmptySpaceComponentType type) {
        super(type);
    }

    EmptySpaceComponent(EmptySpaceComponentType type, VolumeSpec volumeSpec) {
        super(type, volumeSpec);
    }

    /**
     * Empty space has no associated item.
     *
     * @return always {@link ItemStack#EMPTY}
     */
    @Override
    public ItemStack getItemStack() {
        return ItemStack.EMPTY;
    }

    /**
     * Empty space consumes no items regardless of the selected envelope.
     *
     * @param envelope selected payload envelope, or {@code null} when none was selected
     * @return always zero
     */
    @Override
    public int getItemCost(@Nullable PayloadEnvelope envelope) {
        return 0;
    }

    /**
     * Empty space contributes no mass.
     *
     * @param envelope selected payload envelope, or {@code null} when none was selected
     * @return always zero
     */
    @Override
    public double getMassKilograms(@Nullable PayloadEnvelope envelope) {
        return 0.0D;
    }

    @Override
    protected void writeComponentData(NBTTagCompound tag) {}

    @Override
    protected void readComponentData(NBTTagCompound tag) {}

    @Override
    protected void validateComponent(PayloadValidationContext context) {
        VolumeSpec volumeSpec = getVolumeSpec();
        if (!volumeSpec.requiresEnvelope() ||
                Math.abs(volumeSpec.getValue() - EmptySpaceComponentType.DEFAULT_VOLUME_FRACTION) >
                        FRACTION_TOLERANCE) {
            context.error(DIAGNOSTIC_INVALID_SIZING,
                    "Empty space must occupy " + EmptySpaceComponentType.DEFAULT_VOLUME_FRACTION +
                            " of the payload envelope");
        }
    }

    @Override
    public String toString() {
        return "EmptySpaceComponent{volume=" + getVolumeSpec() + "}";
    }

    @Override
    public String getTooltipString(@Nullable PayloadEnvelope envelope) {
        return I18n.format("susy.shell.tooltip.component.empty_space");
    }
}
