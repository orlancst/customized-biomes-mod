package com.customized.biomes.mod;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * Textos que envía el servidor (por ejemplo, /selected_biomes). Llevan el texto en inglés de respaldo:
 * un jugador sin el mod no tiene las traducciones y, sin esto, vería la clave en bruto.
 */
public final class ModText {
	private static final String ENGLISH = "/assets/" + CustomizedBiomesMod.MOD_ID + "/lang/en_us.json";
	private static Map<String, String> english;

	private ModText() {
	}

	public static MutableComponent tr(String key, Object... args) {
		String fallback = english().get(key);
		return fallback == null ? Component.translatable(key, args) : Component.translatableWithFallback(key, fallback, args);
	}

	/** El texto en inglés, o null si no existe la clave. */
	public static String englishOf(String key) {
		return english().get(key);
	}

	private static synchronized Map<String, String> english() {
		if (english != null) return english;
		Map<String, String> result = new HashMap<>();
		try (InputStream in = ModText.class.getResourceAsStream(ENGLISH)) {
			if (in != null) {
				JsonObject json = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				json.entrySet().forEach(entry -> result.put(entry.getKey(), entry.getValue().getAsString()));
			}
		} catch (Exception e) {
			CustomizedBiomesMod.LOGGER.warn("No se pudieron leer los textos en inglés", e);
		}
		english = Map.copyOf(result);
		return english;
	}
}
