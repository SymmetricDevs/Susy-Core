package supersymmetry.client.renderer.handler.entity;

/**
 * Blending mode of a humanoid texture effect preset.
 */
public enum HumanoidTextureEffectMode {

    /**
     * Fades the base pass out while fading the overlay pass in, so translucent parts of the overlay reveal the
     * background at full effect weight.
     */
    CROSSFADE,

    /**
     * Keeps the base pass opaque and fades the overlay pass in on top of it.
     */
    OVERLAY
}
