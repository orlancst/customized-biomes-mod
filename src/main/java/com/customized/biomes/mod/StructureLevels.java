package com.customized.biomes.mod;

import com.customized.biomes.mod.mixin.SpreadingPlacementAccessor;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureSet.StructureSelectionEntry;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement.ExclusionZone;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement.FrequencyReductionMethod;
import net.minecraft.world.level.levelgen.structure.placement.ConcentricRingsStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Frecuencia de las estructuras, de 0 (no aparece) a 10 (por todos lados). El 5 es la del juego;
 * cada nivel dobla o reduce a la mitad la cantidad, con un máximo para no amontonarlas.
 */
public final class StructureLevels {
	public static final int NONE = 0;
	public static final int NORMAL = 5;
	public static final int MAX = 10;

	/** Sin alguna de estas dos no se puede llegar al End: el portal y los blazes solo están ahí. */
	public static final Identifier STRONGHOLDS = Identifier.withDefaultNamespace("strongholds");
	public static final Identifier FORTRESS = Identifier.withDefaultNamespace("fortress");
	public static final Identifier VILLAGES = Identifier.withDefaultNamespace("villages");

	public static final Codec<Map<Identifier, Integer>> CODEC = Codec.unboundedMap(Identifier.CODEC, Codec.intRange(NONE, MAX));

	/** Más juntas que una cada 5 x 5 chunks se montarían unas sobre otras. */
	private static final double MAX_DENSITY = 1.0 / 25;
	private static final int MAX_STRONGHOLDS = 1000;

	/** Estructuras que se ajustan juntas: todas las aldeas, todos los naufragios... */
	public record Group(Identifier id, List<StructureSelectionEntry> structures) {
		public boolean canGenerateIn(Set<Holder<Biome>> biomes) {
			return structures.stream().anyMatch(entry -> entry.structure().value().biomes().stream().anyMatch(biomes::contains));
		}

		private int weight() {
			return structures.stream().mapToInt(StructureSelectionEntry::weight).sum();
		}
	}

	private StructureLevels() {
	}

	/**
	 * Normalmente un grupo por conjunto. Si el conjunto mezcla tipos distintos (fortaleza y bastión),
	 * un grupo por tipo, para poder ajustarlos por separado.
	 */
	public static List<Group> groups(Holder.Reference<StructureSet> set) {
		Map<StructureType<?>, List<StructureSelectionEntry>> byType = new LinkedHashMap<>();
		for (StructureSelectionEntry entry : set.value().structures()) {
			byType.computeIfAbsent(entry.structure().value().type(), type -> new ArrayList<>()).add(entry);
		}
		boolean single = byType.size() == 1;
		return byType.values().stream()
				.map(entries -> new Group(single ? set.key().identifier() : structureId(entries.getFirst(), set), entries))
				.toList();
	}

	private static Identifier structureId(StructureSelectionEntry entry, Holder.Reference<StructureSet> set) {
		return entry.structure().unwrapKey().map(key -> key.identifier()).orElse(set.key().identifier());
	}

	/** Los conjuntos de estructuras que debe usar el generador, con las distancias ya cambiadas. */
	public static List<Holder<StructureSet>> apply(HolderLookup<StructureSet> sets, Set<Holder<Biome>> biomes, Map<Identifier, Integer> levels) {
		List<Holder<StructureSet>> result = new ArrayList<>();
		sets.listElements().forEach(set -> {
			List<Group> groups = groups(set);
			StructurePlacement placement = set.value().placement();
			int firstLevel = level(groups.isEmpty() ? null : groups.getFirst(), levels);
			if (groups.stream().allMatch(group -> level(group, levels) == firstLevel)) {
				if (firstLevel == NORMAL && !avoidsChangedSet(placement, levels)) {
					result.add(set);
				} else if (firstLevel != NONE) {
					result.add(Holder.direct(new StructureSet(set.value().structures(), scale(placement, firstLevel, 1, set.key().identifier()))));
				}
				return;
			}
			// Niveles distintos: cada grupo va por su cuenta, con la parte que le tocaba del conjunto.
			double total = groups.stream().mapToInt(Group::weight).sum();
			for (Group group : groups) {
				int level = level(group, levels);
				if (level == NONE) continue;
				result.add(Holder.direct(new StructureSet(group.structures(), scale(placement, level, group.weight() / total, group.id()))));
			}
		});
		result.removeIf(set -> set.value().structures().stream()
				.noneMatch(entry -> entry.structure().value().biomes().stream().anyMatch(biomes::contains)));
		return List.copyOf(result);
	}

	private static int level(Group group, Map<Identifier, Integer> levels) {
		return group == null ? NORMAL : levels.getOrDefault(group.id(), NORMAL);
	}

	/** Los puestos de saqueadores se alejan de las aldeas "normales", que ya no están donde estaban. */
	private static boolean avoidsChangedSet(StructurePlacement placement, Map<Identifier, Integer> levels) {
		return placement instanceof SpreadingPlacementAccessor spreading && spreading.customizedBiomes$exclusionZone()
				.map(ExclusionZone::otherSet)
				.flatMap(Holder::unwrapKey)
				.filter(key -> levels.containsKey(key.identifier()))
				.isPresent();
	}

	/** share: parte del conjunto que corresponde a este grupo. */
	private static StructurePlacement scale(StructurePlacement placement, int level, double share, Identifier id) {
		if (placement instanceof RandomSpreadStructurePlacement spread) return scaleSpread(spread, level, share, id);
		if (placement instanceof ConcentricRingsStructurePlacement rings) return scaleRings(rings, level);
		return placement; // tipos que no tienen frecuencia: solo se pueden quitar
	}

	/** Cantidad de estructuras por chunk en ese nivel, a partir de la normal. */
	static double density(double normal, int level) {
		if (level <= NORMAL) return normal * Math.pow(2, level - NORMAL);
		double highest = Math.min(1, Math.min(normal * 32, Math.max(MAX_DENSITY, normal * 4)));
		return normal * Math.pow(highest / normal, (level - NORMAL) / (double) (MAX - NORMAL));
	}

	private static StructurePlacement scaleSpread(RandomSpreadStructurePlacement placement, int level, double share, Identifier id) {
		SpreadingPlacementAccessor access = (SpreadingPlacementAccessor) (Object) placement;
		double frequency = access.customizedBiomes$frequency();
		double density = density(frequency * share / Mth.square((double) placement.spacing()), level);
		int spacing = Math.clamp((int) Math.floor(Math.sqrt(frequency / density) + 1e-6), 1, 4096);
		int separation = Math.clamp(Math.round((float) placement.separation() * spacing / placement.spacing()), 0, spacing - 1);
		// Lo que el redondeo de la distancia deja de más se quita con la frecuencia.
		float newFrequency = (float) Math.min(1, density * spacing * spacing);
		FrequencyReductionMethod method = access.customizedBiomes$frequencyReductionMethod();
		if (method == FrequencyReductionMethod.DEFAULT || method == FrequencyReductionMethod.LEGACY_TYPE_1) {
			// Estos dos agrupan los resultados en filas o en bloques de 16 chunks.
			method = FrequencyReductionMethod.LEGACY_TYPE_3;
		}
		// La semilla depende del grupo para que dos con la misma distancia no caigan en el mismo sitio.
		int salt = (access.customizedBiomes$salt() + id.toString().hashCode()) & Integer.MAX_VALUE;
		return new RandomSpreadStructurePlacement(placement.locateOffset(), method, newFrequency, salt, Optional.empty(),
				spacing, separation, placement.spreadType());
	}

	/** Las strongholds van en anillos alrededor del origen: se acercan o se alejan los anillos. */
	private static StructurePlacement scaleRings(ConcentricRingsStructurePlacement placement, int level) {
		SpreadingPlacementAccessor access = (SpreadingPlacementAccessor) (Object) placement;
		double ratio = Math.pow(2, level - NORMAL);
		int distance = Math.clamp(Math.round(placement.distance() / Math.sqrt(ratio)), 1, 1023);
		// Con los anillos más juntos hacen falta más para cubrir la misma zona.
		int count = Math.clamp(Math.round(placement.count() * Math.max(1, ratio)), 1, Math.max(MAX_STRONGHOLDS, placement.count()));
		return new ConcentricRingsStructurePlacement(placement.locateOffset(), access.customizedBiomes$frequencyReductionMethod(),
				access.customizedBiomes$frequency(), access.customizedBiomes$salt(), access.customizedBiomes$exclusionZone(),
				distance, placement.spread(), count, placement.preferredBiomes());
	}

	/** Nombre traducido del grupo; para los de otros mods, su id escrito de forma legible. */
	public static Component name(Identifier id) {
		String key = "structure." + CustomizedBiomesMod.MOD_ID + "." + id.toLanguageKey();
		String english = ModText.englishOf(key);
		return Component.translatableWithFallback(key, english != null ? english : readable(id));
	}

	private static String readable(Identifier id) {
		String text = id.getPath().replace('_', ' ').replace('/', ' ');
		return text.isEmpty() ? id.toString() : Character.toUpperCase(text.charAt(0)) + text.substring(1);
	}

	/** "8: Muy común". */
	public static Component levelName(int level) {
		return ModText.tr("structure_level." + CustomizedBiomesMod.MOD_ID + "." + level);
	}
}
