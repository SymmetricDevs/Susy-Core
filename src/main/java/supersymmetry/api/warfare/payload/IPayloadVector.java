package supersymmetry.api.warfare.payload;

import org.jspecify.annotations.Nullable;

public interface IPayloadVector {

    void setPayload(@Nullable Payload payload);

    @Nullable
    Payload getPayload();

}
