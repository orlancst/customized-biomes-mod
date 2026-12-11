package com.customized.biomes.mod.client;

import com.customized.biomes.mod.CustomizedBiomesMod;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/** Plantillas del jugador, en config/customized-biomes-mod/templates.json: sirven para todos sus mundos. */
public final class TemplateStorage {
	private static final Path FILE =
			FabricLoader.getInstance().getConfigDir().resolve(CustomizedBiomesMod.MOD_ID).resolve("templates.json");
	private static final Codec<List<BiomeTemplate>> CODEC = BiomeTemplate.CODEC.listOf();

	private TemplateStorage() {
	}

	public static List<BiomeTemplate> load() {
		if (!Files.exists(FILE)) return List.of();
		try {
			return CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(Files.readString(FILE))).getOrThrow();
		} catch (IOException | RuntimeException e) {
			CustomizedBiomesMod.LOGGER.error("No se pudieron leer las plantillas de {}", FILE, e);
			// Se aparta el archivo dañado para que al guardar no se pierda lo que contenga.
			try {
				Files.move(FILE, FILE.resolveSibling("templates.json.broken"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException moveError) {
				CustomizedBiomesMod.LOGGER.error("No se pudo apartar el archivo dañado", moveError);
			}
			return List.of();
		}
	}

	public static void save(List<BiomeTemplate> templates) throws IOException {
		JsonElement json = CODEC.encodeStart(JsonOps.INSTANCE, templates).getOrThrow();
		Files.createDirectories(FILE.getParent());
		// Se escribe aparte y luego se sustituye: si algo falla a medias, el archivo anterior queda intacto.
		Path temporary = FILE.resolveSibling("templates.json.tmp");
		Files.writeString(temporary, new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json));
		Files.move(temporary, FILE, StandardCopyOption.REPLACE_EXISTING);
	}
}
