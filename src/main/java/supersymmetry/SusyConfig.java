package supersymmetry;

import net.minecraftforge.common.config.Config;

@Config(modid = Supersymmetry.MODID, name = Supersymmetry.MODID + "/" + Supersymmetry.MODID)
public class SusyConfig {

    /**
     * Rendering and animation mode selected for humanoid NPCs.
     */
    public enum HumanoidAnimationMode {

        /** Uses the full hybrid animation pipeline (procedural locomotion plus authored clips). */
        HYBRID,

        /** Uses the vanilla-style biped fallback pose instead of procedural layers. */
        FALLBACK,

        /** Applies only authored GeckoLib clips and leaves unanimated bones at rest. */
        AUTHORED_ONLY
    }

    @Config.Comment({ "Whether or not to disable Long-Distance Item Pipe recipes.", "Default: true" })
    @Config.RequiresMcRestart
    public static boolean disableLdItemPipes = true;

    @Config.Comment({ "Ban certain items from space." })
    @Config.RequiresMcRestart
    public static String[] bannedSpaceItems = {};

    @Config.Comment({ "Minimum sample rate for speaker audio playback in Hz.", "Default: 128" })
    @Config.RangeInt(min = 0)
    public static int speakerMinRate = 128;

    @Config.Comment({ "Maximum sample rate for speaker audio playback in Hz.", "Default: 22050" })
    @Config.RangeInt(min = 1)
    public static int speakerMaxRate = 22050;

    @Config.Comment({ "Maximum duration of a single speaker audio chunk in seconds.", "Default: 2.0" })
    @Config.RangeDouble(min = 0.05)
    public static double speakerMaxDuration = 2.0;

    @Config.Comment({ "Minimum duration of a single speaker audio chunk in seconds.", "Default: 0.03" })
    @Config.RangeDouble(min = 0.0)
    public static double speakerMinDuration = 0.03;

    @Config.Comment({
            "Enable missing model generation. Disable vintage fix and UT fancy missing models for this to work.",
            "Default: false" })
    @Config.RequiresMcRestart
    public static boolean enableMissingModelGen = false;

    // Remove this with Techguns. Techguns particle culling distance. This is a client-side only config, but it is
    // stored in the server config file.
    @Config.Comment({
            "Distance in blocks beyond which Techguns' client-side particles are not drawn.",
            "Techguns draws its whole particle list every frame without distance culling, and its trail effects keep",
            "running after their parent entity leaves the client world, so invisible particles accumulate. This is suboptimal.",
            "0 disables the cull.",
            "Default: 128" })
    @Config.RangeDouble(min = 0.0)
    public static double techgunsParticleCullDistance = 128.0;

    // Client-side only config, stored in the server config file for consistency with the rest of the mod's options.
    /**
     * Humanoid NPC animation mode. HYBRID uses the procedural animation pipeline, FALLBACK uses the
     * vanilla-style biped pose, and AUTHORED_ONLY plays only authored GeckoLib clips.
     */
    @Config.Comment({
            "Humanoid NPC animation mode.",
            "HYBRID uses procedural locomotion plus authored clips.",
            "FALLBACK uses the vanilla-style biped fallback pose.",
            "AUTHORED_ONLY plays only authored GeckoLib clips and leaves unanimated bones at rest.",
            "Default: HYBRID" })
    public static HumanoidAnimationMode humanoidAnimationMode = HumanoidAnimationMode.HYBRID;
}
