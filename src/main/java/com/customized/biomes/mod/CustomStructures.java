package com.customized.biomes.mod;

import net.minecraft.resources.Identifier;
import net.minecraft.world.level.chunk.ChunkGenerator;

import java.util.Map;

/**
 * Frecuencia de las estructuras de una dimensión, botín de sus cofres y apariciones de mobs, guardados en su
 * generador (lo implementa NoiseBasedChunkGeneratorMixin). Solo contienen lo que no es normal.
 */
public interface CustomStructures {
	Map<Identifier, Integer> customizedBiomes$structureLevels();

	void customizedBiomes$setStructureLevels(Map<Identifier, Integer> levels);

	Map<Identifier, Integer> customizedBiomes$lootLevels();

	void customizedBiomes$setLootLevels(Map<Identifier, Integer> levels);

	MobRates customizedBiomes$mobRates();

	void customizedBiomes$setMobRates(MobRates rates);

	static Map<Identifier, Integer> lootOf(ChunkGenerator generator) {
		return generator instanceof CustomStructures custom ? custom.customizedBiomes$lootLevels() : Map.of();
	}

	static Map<Identifier, Integer> of(ChunkGenerator generator) {
		return generator instanceof CustomStructures custom ? custom.customizedBiomes$structureLevels() : Map.of();
	}
}
