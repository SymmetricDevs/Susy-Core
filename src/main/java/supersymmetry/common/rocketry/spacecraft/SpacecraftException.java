package supersymmetry.common.rocketry.spacecraft;

import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;

/**
 * Thrown when a spacecraft cannot do what it was told to, with a reason that can be shown to players.
 */
public class SpacecraftException extends IllegalArgumentException {

    private final transient ITextComponent text;

    /**
     * @param key
     *            the end of the translation key, after {@code susy.spacecraft.error.}
     */
    public SpacecraftException(String key, Object... args) {
        super(key);
        this.text = new TextComponentTranslation("susy.spacecraft.error." + key, args);
    }

    public ITextComponent getText() {
        return this.text;
    }
}
