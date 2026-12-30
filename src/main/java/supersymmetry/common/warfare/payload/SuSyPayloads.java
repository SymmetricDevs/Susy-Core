package supersymmetry.common.warfare.payload;

import static supersymmetry.api.util.SuSyUtility.susyId;

import net.minecraft.util.ResourceLocation;

import supersymmetry.api.warfare.payload.PayloadComponentTypeRegistry;
import supersymmetry.api.warfare.payload.PayloadEnvelopeRegistry;
import supersymmetry.api.warfare.payload.PayloadEnvelopeType;
import supersymmetry.api.warfare.payload.PayloadFactory;
import supersymmetry.common.item.SuSyMetaItems;
import supersymmetry.common.warfare.payload.components.*;
import supersymmetry.common.warfare.payload.envelopes.ArtilleryShellEnvelopeType;
import supersymmetry.common.warfare.payload.envelopes.BombShellEnvelopeType;

/**
 * Built-in payload content registration.
 * Calls {@link #register()} during startup before payloads are read from NBT. Components, envelope
 * types and envelope size classes should be registered here with their appropriate registries,
 * after which the registries are frozen.
 */
public final class SuSyPayloads {

    /** Stable identifiers for envelope types. */
    public static final ResourceLocation ARTILLERY_SHELL_TYPE = susyId("artillery_shell");
    public static final ResourceLocation BOMB_SHELL_TYPE = susyId("bomb_shell");

    /** Stable identifiers for artillery shell size classes. */
    public static final ResourceLocation ARTILLERY_SHELL_50MM = susyId("artillery_shell_50mm");
    public static final ResourceLocation ARTILLERY_SHELL_380MM = susyId("artillery_shell_380mm");

    /** Stable identifiers for artillery shell size classes. */
    public static final ResourceLocation BOMB_SHELL_100MM = susyId("bomb_shell_100mm");
    public static final ResourceLocation BOMB_SHELL_200MM = susyId("bomb_shell_200mm");
    public static final ResourceLocation BOMB_SHELL_400MM = susyId("bomb_shell_400mm");
    public static final ResourceLocation BOMB_SHELL_1000MM = susyId("bomb_shell_1000mm");

    private static boolean registered;

    private SuSyPayloads() {}

    /**
     * Registers built-in payload types, components, envelope types and envelope size classes, then
     * freezes the payload registries. Calling this method more than once has no further effect.
     */
    public static void register() {
        if (registered) {
            return;
        }
        PayloadFactory.register(AssembledPayload.TYPE, AssembledPayload::new);
        PayloadComponentTypeRegistry.register(EmptySpaceComponentType.INSTANCE);
        PayloadComponentTypeRegistry.register(ConicalLinerComponentType.INSTANCE);
        PayloadComponentTypeRegistry.register(ExplosiveChargeComponentType.INSTANCE);
        PayloadComponentTypeRegistry.register(BallastComponentType.INSTANCE);
        PayloadComponentTypeRegistry.register(FragComponentType.INSTANCE);

        // Payload envelope types registration
        PayloadEnvelopeType artilleryShell = PayloadEnvelopeRegistry.registerType(
                new ArtilleryShellEnvelopeType(ARTILLERY_SHELL_TYPE));
        PayloadEnvelopeType bombShell = PayloadEnvelopeRegistry.registerType(
                new BombShellEnvelopeType(BOMB_SHELL_TYPE));

        // Payload envelope base size classes registration
        PayloadEnvelopeRegistry.registerEnvelope(artilleryShell, ARTILLERY_SHELL_50MM,
                ArtilleryShellEnvelopeType.REFERENCE_CALIBER_MILLIMETRES, "50 mm", SuSyMetaItems.ARTILLERY_SHELL_50MM);
        PayloadEnvelopeRegistry.registerEnvelope(bombShell, BOMB_SHELL_100MM,
                BombShellEnvelopeType.REFERENCE_DIAMETER_MILLIMETRES, "100 mm", SuSyMetaItems.BOMB_SHELL_100MM);

        // Artillery envelopes registration
        PayloadEnvelopeRegistry.registerEnvelope(artilleryShell, ARTILLERY_SHELL_380MM, 380.0D, "380 mm",
                SuSyMetaItems.ARTILLERY_SHELL_380MM);

        // Bomb envelopes registration
        PayloadEnvelopeRegistry.registerEnvelope(bombShell, BOMB_SHELL_200MM, 200.0D, "200 mm",
                SuSyMetaItems.BOMB_SHELL_200MM);
        PayloadEnvelopeRegistry.registerEnvelope(bombShell, BOMB_SHELL_400MM, 400.0D, "400 mm",
                SuSyMetaItems.BOMB_SHELL_400MM);
        PayloadEnvelopeRegistry.registerEnvelope(bombShell, BOMB_SHELL_1000MM, 1000.0D, "1000 mm",
                SuSyMetaItems.BOMB_SHELL_1000MM);

        PayloadFactory.freeze();
        PayloadComponentTypeRegistry.freeze();
        PayloadEnvelopeRegistry.freeze();
        registered = true;
    }
}
