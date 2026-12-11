package com.customized.biomes.mod;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.stream.Stream;

/** Consulta de solo lectura: los biomas elegidos al crear el mundo y su porcentaje. */
public final class SelectedBiomes {
	/** biomes está vacía si la dimensión usa la generación normal del juego. */
	public record Dimension(Component name, List<Entry> biomes, List<Structure> structures, List<Structure> loot, List<Structure> mobs) {
		public boolean isNormal() {
			return biomes.isEmpty() && structures.isEmpty() && loot.isEmpty() && mobs.isEmpty();
		}
	}

	/** Una estructura cuya frecuencia o cuyo botín no es el normal, o un mob que aparece más o menos de lo normal. */
	public record Structure(Component name, Component level) {
	}

	/** percentage va en centésimas (12.5 % = 1250). */
	public record Entry(Component name, int percentage) {
		public Component percentageText() {
			return Component.literal(BiomePercentages.format(percentage) + "%");
		}
	}

	private SelectedBiomes() {
	}

	/** Las tres dimensiones del juego. Lista vacía si ninguna está personalizada. */
	public static List<Dimension> of(MinecraftServer server) {
		List<Dimension> dimensions = new ArrayList<>();
		for (ResourceKey<Level> key : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) {
			ServerLevel level = server.getLevel(key);
			if (level != null) {
				dimensions.add(new Dimension(dimensionName(key), biomesOf(level), structuresOf(level), lootOf(level), mobsOf(level)));
			}
		}
		return dimensions.stream().allMatch(Dimension::isNormal) ? List.of() : dimensions;
	}

	/** De mayor a menor porcentaje, con las cuevas al final. */
	private static List<Entry> biomesOf(ServerLevel level) {
		if (!(level.getChunkSource().getGenerator().getBiomeSource() instanceof WeightedBiomeSource source)) {
			return List.of();
		}
		Comparator<Entry> byPercentage = Comparator.comparingInt(Entry::percentage).reversed();
		return Stream.concat(
				source.percentages().entrySet().stream().map(e -> new Entry(biomeName(e.getKey()), e.getValue())).sorted(byPercentage),
				source.cavePercentages().entrySet().stream().map(e -> new Entry(caveName(e.getKey()), e.getValue())).sorted(byPercentage)
		).toList();
	}

	private static List<Structure> structuresOf(ServerLevel level) {
		return sorted(CustomStructures.of(level.getChunkSource().getGenerator()), StructureLevels::name, StructureLevels::levelName);
	}

	private static List<Structure> lootOf(ServerLevel level) {
		return sorted(CustomStructures.lootOf(level.getChunkSource().getGenerator()), StructureLevels::name, StructureLoot::levelName);
	}

	private static List<Structure> mobsOf(ServerLevel level) {
		return sorted(MobRates.of(level).percentages(), MobRates::name, MobRates::percentageText);
	}

	/** De mayor a menor nivel. */
	private static List<Structure> sorted(Map<Identifier, Integer> levels, Function<Identifier, Component> name, IntFunction<Component> levelName) {
		return levels.entrySet().stream()
				.sorted(Map.Entry.<Identifier, Integer>comparingByValue().reversed().thenComparing(Map.Entry.comparingByKey()))
				.map(entry -> new Structure(name.apply(entry.getKey()), levelName.apply(entry.getValue())))
				.toList();
	}

	/** Sirve tanto para la clave del nivel como para la de su generador: comparten id. */
	public static Component dimensionName(ResourceKey<?> dimension) {
		return ModText.tr("dimension." + CustomizedBiomesMod.MOD_ID + "." + dimension.identifier().getPath());
	}

	/** "Cuevas heladas (bajo tierra)": su porcentaje no cuenta en el 100 % de la superficie. */
	public static Component caveName(Holder<Biome> biome) {
		return ModText.tr("biome." + CustomizedBiomesMod.MOD_ID + ".underground", biomeName(biome));
	}

	/** Nombre traducido del bioma, o su id si no tiene traducción. */
	public static Component biomeName(Holder<Biome> biome) {
		Identifier id = biome.unwrapKey().orElseThrow().identifier();
		return Component.translatableWithFallback(id.toLanguageKey("biome"), id.toString());
	}
}
