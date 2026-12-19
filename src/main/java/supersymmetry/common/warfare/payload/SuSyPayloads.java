package supersymmetry.common.warfare.payload;

import supersymmetry.api.warfare.payload.PayloadComponentTypeRegistry;
import supersymmetry.api.warfare.payload.PayloadFactory;
import supersymmetry.common.warfare.payload.components.ConicalLinerComponentType;

/**
 * Built-in payload content registration.
 * Call {@link #register()} during startup before payloads are read from NBT. Later milestone steps
 * add built-in component types and the initial envelope here and wire the call into mod startup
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
        registered = true;
    }
}
