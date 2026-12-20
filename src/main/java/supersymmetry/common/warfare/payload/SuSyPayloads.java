package supersymmetry.common.warfare.payload;

import supersymmetry.api.warfare.payload.PayloadComponentTypeRegistry;
import supersymmetry.api.warfare.payload.PayloadFactory;
import supersymmetry.common.warfare.payload.components.ConicalLinerComponentType;
import supersymmetry.common.warfare.payload.components.ExplosiveChargeComponentType;

/**
 * Built-in payload content registration.
 * Calls {@link #register()} during startup before payloads are read from NBT.
 * Components should be registered here with their appropriate type.
 */
public final class SuSyPayloads {

    private static boolean registered;

    private SuSyPayloads() {}

    /**
     * Registers built-in payload types. Calling this method more than once has no further effect.
     */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        PayloadFactory.register(AssembledPayload.TYPE, AssembledPayload::fromNbt);
        PayloadComponentTypeRegistry.register(ConicalLinerComponentType.INSTANCE);
        PayloadComponentTypeRegistry.register(ExplosiveChargeComponentType.INSTANCE);
        registered = true;
    }
}
