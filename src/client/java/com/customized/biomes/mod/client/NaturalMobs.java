package com.customized.biomes.mod.client;

import com.customized.biomes.mod.MobRates;
import com.customized.biomes.mod.StructureLevels;
import net.minecraft.core.Holder;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.structures.NetherFortressStructure;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/** Qué mobs pueden aparecer de forma natural, según los datos del juego y de los mods instalados. */
final class NaturalMobs {
	private NaturalMobs() {
	}

	static Set<EntityType<?>> find(ResourceKey<LevelStem> dimension, DimensionType type, Collection<Holder<Biome>> biomes,
			Collection<StructureLevels.Group> structures) {
		Set<EntityType<?>> mobs = new HashSet<>();
		MobSpawnSettings base = type.attributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, MobSpawnSettings.EMPTY);
		for (Holder<Biome> biome : biomes) {
			MobSpawnSettings settings = biome.value().getAttributes().applyModifier(EnvironmentAttributes.NATURAL_MOB_SPAWNS, base);
			for (MobCategory category : MobCategory.values()) add(mobs, settings.getMobsToSpawn(category));
		}
		// Algunas estructuras tienen sus propios mobs: guardianes, brujas, blazes...
		for (StructureLevels.Group group : structures) {
			group.structures().forEach(entry -> {
				entry.structure().value().spawnOverrides().values().forEach(override -> add(mobs, override.spawns()));
				if (entry.structure().value().type() == StructureType.FORTRESS) add(mobs, NetherFortressStructure.FORTRESS_ENEMIES);
			});
		}
		if (dimension == LevelStem.OVERWORLD) {
			// Estos no están en ninguna lista: el juego los hace aparecer aparte.
			mobs.add(EntityTypes.PHANTOM);
			mobs.add(EntityTypes.PILLAGER);
			mobs.add(EntityTypes.WANDERING_TRADER);
			if (structures.stream().anyMatch(group -> group.id().equals(StructureLevels.VILLAGES))) {
				mobs.add(EntityTypes.CAT);
				mobs.addAll(MobRates.COME_WITH_VILLAGES);
			}
		}
		return mobs;
	}

	private static void add(Set<EntityType<?>> mobs, WeightedList<SpawnerData> list) {
		for (Weighted<SpawnerData> mob : list.unwrap()) {
			if (mob.weight() > 0) mobs.add(mob.value().type());
		}
	}
}
