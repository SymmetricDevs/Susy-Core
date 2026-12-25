package supersymmetry.client.renderer.handler.entity;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.IResource;
import net.minecraft.util.ResourceLocation;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import supersymmetry.Supersymmetry;
import supersymmetry.api.SusyLog;

/**
 * Client-side registry of data-driven humanoid texture effect presets.
 * Presets are loaded once from {@code assets/susy/humanoid/texture_effects.json} on first use. Invalid or missing
 * entries are logged once and skipped so rendering falls back to the base pass.
 */
public final class HumanoidTextureEffectPresets {

    /** Resource location of the preset definition file. */
    private static final ResourceLocation PRESET_RESOURCE = new ResourceLocation(Supersymmetry.MODID,
            "humanoid/texture_effects.json");

    /** Loaded presets keyed by preset id; {@code null} until the first load attempt. */
    private static Map<String, HumanoidTextureEffectPreset> presets;

    /** Preset ids that have already been logged as missing. */
    private static final Set<String> LOGGED_MISSING = new HashSet<>();

    /**
     * Utility class constructor.
     */
    private HumanoidTextureEffectPresets() {}

    /**
     * Resolves a texture effect preset by id.
     * The preset file is loaded lazily on first use. Unknown ids are logged once per id and return {@code null}.
     *
     * @param presetId the effect preset id, or {@code null} when no preset is referenced
     * @return the resolved preset, or {@code null} when the id is empty, unknown or invalid
     */
    public static HumanoidTextureEffectPreset get(String presetId) {
        if (presetId == null || presetId.isEmpty()) {
            return null;
        }
        ensureLoaded();
        HumanoidTextureEffectPreset preset = presets.get(presetId);
        if (preset == null && LOGGED_MISSING.add(presetId)) {
            SusyLog.logger.warn("Unknown humanoid texture effect preset '{}'; skipping overlay pass.", presetId);
        }
        return preset;
    }

    /**
     * Loads and validates the preset file once.
     */
    private static void ensureLoaded() {
        if (presets != null) {
            return;
        }
        Map<String, HumanoidTextureEffectPreset> loaded = new HashMap<>();
        try (IResource resource = Minecraft.getMinecraft().getResourceManager().getResource(PRESET_RESOURCE)) {
            try (Reader reader = new InputStreamReader(resource.getInputStream(), StandardCharsets.UTF_8)) {
                JsonElement root = new JsonParser().parse(reader);
                if (!root.isJsonObject()) {
                    SusyLog.logger.warn("Humanoid texture effect preset file {} must contain a JSON object.",
                            PRESET_RESOURCE);
                } else {
                    loadPresets(root.getAsJsonObject(), loaded);
                }
            }
        } catch (IOException | JsonParseException e) {
            SusyLog.logger.warn("Failed to load humanoid texture effect presets from {}: {}", PRESET_RESOURCE,
                    e.getMessage());
        }
        presets = Collections.unmodifiableMap(loaded);
    }

    /**
     * Parses all preset entries from the root JSON object.
     *
     * @param root   the parsed root object
     * @param loaded the map receiving valid presets
     */
    private static void loadPresets(JsonObject root, Map<String, HumanoidTextureEffectPreset> loaded) {
        for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
            String presetId = entry.getKey();
            try {
                if (presetId == null || presetId.isEmpty()) {
                    throw new IllegalArgumentException("preset id must not be empty");
                }
                if (!entry.getValue().isJsonObject()) {
                    throw new IllegalArgumentException("preset definition must be an object");
                }
                loaded.put(presetId, parsePreset(entry.getValue().getAsJsonObject()));
            } catch (RuntimeException e) {
                SusyLog.logger.warn("Skipping invalid humanoid texture effect preset '{}': {}", presetId,
                        e.getMessage());
            }
        }
    }

    /**
     * Parses a single preset definition.
     *
     * @param object the preset JSON object
     * @return the validated preset
     */
    private static HumanoidTextureEffectPreset parsePreset(JsonObject object) {
        String textureString = requireString(object, "texture");
        ResourceLocation texture = new ResourceLocation(textureString);
        String modeString = requireString(object, "mode");
        HumanoidTextureEffectMode mode;
        try {
            mode = HumanoidTextureEffectMode.valueOf(modeString.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("unknown mode '" + modeString + "'");
        }
        int startDelayTicks = getInt(object, "start_delay_ticks", 0);
        int fadeInTicks = getInt(object, "fade_in_ticks", 0);
        int holdTicks = getInt(object, "hold_ticks", HumanoidTextureEffectPreset.HOLD_FOREVER);
        int fadeOutTicks = getInt(object, "fade_out_ticks", 0);
        float maxAlpha = getFloat(object, "max_alpha", 1.0F);
        return new HumanoidTextureEffectPreset(texture, mode, startDelayTicks, fadeInTicks, holdTicks, fadeOutTicks,
                maxAlpha);
    }

    /**
     * Reads a required string field from a JSON object.
     *
     * @param object the JSON object
     * @param key    the field name
     * @return the non-empty string value
     */
    private static String requireString(JsonObject object, String key) {
        JsonElement element = object.get(key);
        if (element == null || !element.isJsonPrimitive()) {
            throw new IllegalArgumentException("missing or invalid string field '" + key + "'");
        }
        JsonPrimitive primitive = element.getAsJsonPrimitive();
        if (!primitive.isString()) {
            throw new IllegalArgumentException("field '" + key + "' must be a string");
        }
        String value = primitive.getAsString();
        if (value.isEmpty()) {
            throw new IllegalArgumentException("field '" + key + "' must not be empty");
        }
        return value;
    }

    /**
     * Reads an optional integer field from a JSON object.
     *
     * @param object       the JSON object
     * @param key          the field name
     * @param defaultValue the value used when the field is absent
     * @return the integer value
     */
    private static int getInt(JsonObject object, String key, int defaultValue) {
        JsonElement element = object.get(key);
        if (element == null) {
            return defaultValue;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("field '" + key + "' must be a number");
        }
        return element.getAsInt();
    }

    /**
     * Reads an optional float field from a JSON object.
     *
     * @param object       the JSON object
     * @param key          the field name
     * @param defaultValue the value used when the field is absent
     * @return the float value
     */
    private static float getFloat(JsonObject object, String key, float defaultValue) {
        JsonElement element = object.get(key);
        if (element == null) {
            return defaultValue;
        }
        if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("field '" + key + "' must be a number");
        }
        return element.getAsFloat();
    }
}
