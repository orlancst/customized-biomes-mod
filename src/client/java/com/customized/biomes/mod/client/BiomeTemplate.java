package com.customized.biomes.mod.client;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.customized.biomes.mod.BiomePercentages;
import com.customized.biomes.mod.MobRates;
import com.customized.biomes.mod.StructureLevels;
import com.customized.biomes.mod.StructureLoot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Una selección de biomas con nombre. Solo cambia las dimensiones que contiene. */
public record BiomeTemplate(String name, Map<ResourceKey<LevelStem>, Selection> dimensions) {
	/**
	 * Biomas (por id, para tolerar los de mods que ya no estén) con su porcentaje en centésimas.
	 * structures y loot (botín) son los niveles distintos del normal; si falta structures, la plantilla
	 * no cambia las estructuras ni su botín. Igual con mobs, que va en % de lo normal.
	 */
	public record Selection(Map<Identifier, Integer> percentages, boolean islands,
			Optional<Map<Identifier, Integer>> structures, Map<Identifier, Integer> loot, Optional<MobRates> mobs) {
		public static final Codec<Selection> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.unboundedMap(Identifier.CODEC, Codec.intRange(1, BiomePercentages.TOTAL)).fieldOf("biomes").forGetter(Selection::percentages),
				Codec.BOOL.optionalFieldOf("islands", false).forGetter(Selection::islands),
				StructureLevels.CODEC.optionalFieldOf("structures").forGetter(Selection::structures),
				StructureLoot.CODEC.optionalFieldOf("loot", Map.of()).forGetter(Selection::loot),
				MobRates.CODEC.optionalFieldOf("mobs").forGetter(Selection::mobs)
		).apply(i, Selection::new));
	}

	public static final Codec<BiomeTemplate> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("name").forGetter(BiomeTemplate::name),
			Codec.unboundedMap(ResourceKey.codec(Registries.LEVEL_STEM), Selection.CODEC).fieldOf("dimensions").forGetter(BiomeTemplate::dimensions)
	).apply(i, BiomeTemplate::new));

	/** Plantillas incluidas en el mod. Su nombre es la parte final de la clave de traducción. */
	public static final List<BiomeTemplate> BUILT_IN = List.of(
			// Las cuevas van aparte: no cuentan en el 100 % de la superficie.
			overworld("ice_age", false, Map.of(
					"ice_caves", 50,
					"snowy_plains", 30, "snowy_taiga", 25, "grove", 15, "snowy_slopes", 10, "ice_spikes", 10, "frozen_peaks", 5,
					"jagged_peaks", 5)),
			overworld("wild_west", false, Map.of(
					"desert", 40, "badlands", 20, "savanna", 15, "eroded_badlands", 10, "wooded_badlands", 10, "savanna_plateau", 5)),
			overworld("amazon", false, Map.of(
					"jungle", 40, "sparse_jungle", 15, "bamboo_jungle", 15, "swamp", 15, "mangrove_swamp", 15)),
			// La tierra suma 15 %: es la parte del mapa que ocuparán las islas.
			overworld("ocean_islands", true, Map.of(
					"ocean", 25, "deep_ocean", 20, "lukewarm_ocean", 15, "deep_lukewarm_ocean", 15, "warm_ocean", 10,
					"beach", 4, "plains", 3, "forest", 3, "jungle", 3, "mushroom_fields", 2)),
			overworld("fairy_tale", false, Map.of(
					"lush_caves", 50,
					"cherry_grove", 30, "flower_forest", 25, "meadow", 20, "sunflower_plains", 15, "birch_forest", 10)),
			overworld("horror", false, Map.of(
					"deep_dark", 50,
					"dark_forest", 45, "pale_garden", 35, "swamp", 20)),
			overworld("great_forest", false, Map.of(
					"forest", 25, "dappled_forest", 20, "old_growth_spruce_taiga", 15, "old_growth_pine_taiga", 15,
					"old_growth_birch_forest", 15, "birch_forest", 10)),
			overworld("mountain_range", false, Map.of(
					"dripstone_caves", 50,
					"stony_peaks", 25, "jagged_peaks", 20, "windswept_hills", 20, "meadow", 15,
					"windswept_forest", 10, "windswept_gravelly_hills", 10)),
			overworld("safari", false, Map.of(
					"savanna", 50, "savanna_plateau", 20, "windswept_savanna", 15, "sparse_jungle", 15)));

	private static BiomeTemplate overworld(String name, boolean islands, Map<String, Integer> percentages) {
		Map<Identifier, Integer> biomes = new LinkedHashMap<>();
		percentages.forEach((biome, percentage) -> biomes.put(Identifier.withDefaultNamespace(biome), percentage * 100));
		return new BiomeTemplate(name, Map.of(LevelStem.OVERWORLD, new Selection(biomes, islands, Optional.empty(), Map.of(), Optional.empty())));
	}

	public int biomeCount() {
		return dimensions.values().stream().mapToInt(selection -> selection.percentages().size()).sum();
	}
}
