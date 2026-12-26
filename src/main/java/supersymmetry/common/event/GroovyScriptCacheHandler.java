package supersymmetry.common.event;

import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;

import com.cleanroommc.groovyscript.event.ScriptRunEvent;

import gregtech.api.recipes.ingredients.GTRecipeOreInput;
import supersymmetry.Supersymmetry;

/**
 * Workaround for GTCEu 2.8.10-beta (missing PR #2771): on dedicated servers with JEI integration
 * enabled GTCEu skips its ore-dict input cache refresh and the JEI plugin never runs, leaving
 * script-added ore entries (e.g. SUSY circuits in circuitLv) rejected by recipe matching.
 * Remove once the pack ships a GTCEu build containing PR #2771.
 */
@Mod.EventBusSubscriber(modid = Supersymmetry.MODID)
public final class GroovyScriptCacheHandler {

    private GroovyScriptCacheHandler() {}

    @SubscribeEvent
    public static void onScriptsLoaded(ScriptRunEvent.Post event) {
        if (FMLCommonHandler.instance().getSide().isServer()) {
            GTRecipeOreInput.refreshStackCache();
        }
    }
}
