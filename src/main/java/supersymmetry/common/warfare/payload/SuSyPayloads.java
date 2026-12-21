package supersymmetry.common.warfare.payload;

import static supersymmetry.api.util.SuSyUtility.susyId;

import net.minecraft.util.ResourceLocation;

import supersymmetry.api.warfare.payload.PayloadComponentTypeRegistry;
import supersymmetry.api.warfare.payload.PayloadEnvelopeRegistry;
import supersymmetry.api.warfare.payload.PayloadEnvelopeType;
import supersymmetry.api.warfare.payload.PayloadFactory;
import supersymmetry.common.warfare.payload.components.ConicalLinerComponentType;
import supersymmetry.common.warfare.payload.components.ExplosiveChargeComponentType;
import supersymmetry.common.warfare.payload.envelopes.ArtilleryShellEnvelopeType;

/**
 * Built-in payload content registration.
 * Calls {@link #register()} during startup before payloads are read from NBT. Components, envelope
 * types and envelope size classes should be registered here with their appropriate registries,
 * after which the registries are frozen.
 */
public final class SuSyPayloads {

    /** Stable identifier of the built-in artillery shell envelope type. */
    public static final ResourceLocation ARTILLERY_SHELL_TYPE = susyId("artillery_shell");
    /** Stable identifier of the built-in 50 mm artillery shell envelope. */
    public static final ResourceLocation ARTILLERY_SHELL_50MM = susyId("artillery_shell_50mm");
    /** Stable identifier of the built-in 380 mm artillery shell envelope. */
    public static final ResourceLocation ARTILLERY_SHELL_380MM = susyId("artillery_shell_380mm");

    private static boolean registered;

    private SuSyPayloads() {}

    /**
     * Registers built-in payload types, components, envelope types and envelope size classes, then
     * freezes the payload registries. Calling this method more than once has no further effect.
     */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        PayloadFactory.register(AssembledPayload.TYPE, AssembledPayload::new);
        PayloadComponentTypeRegistry.register(ConicalLinerComponentType.INSTANCE);
        PayloadComponentTypeRegistry.register(ExplosiveChargeComponentType.INSTANCE);

        // Payload envelope types registration
        PayloadEnvelopeType artilleryShell = PayloadEnvelopeRegistry.registerType(
                new ArtilleryShellEnvelopeType(ARTILLERY_SHELL_TYPE));

        // Payload envelope base size classes registration
        PayloadEnvelopeRegistry.registerEnvelope(artilleryShell, ARTILLERY_SHELL_50MM,
                ArtilleryShellEnvelopeType.REFERENCE_CALIBER_MILLIMETRES, "50 mm");

        // Artillery envelopes registration
        PayloadEnvelopeRegistry.registerEnvelope(artilleryShell, ARTILLERY_SHELL_380MM, 380.0D, "380 mm");

        PayloadFactory.freeze();
        PayloadComponentTypeRegistry.freeze();
        PayloadEnvelopeRegistry.freeze();
        registered = true;
    }
}
