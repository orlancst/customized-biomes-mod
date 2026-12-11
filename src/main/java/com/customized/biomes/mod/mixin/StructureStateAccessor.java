package com.customized.biomes.mod.mixin;

import net.minecraft.core.Holder;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;

/** Permite crear el estado con una lista propia de estructuras (el constructor es privado). */
@Mixin(ChunkGeneratorStructureState.class)
public interface StructureStateAccessor {
	@Invoker("<init>")
	static ChunkGeneratorStructureState customizedBiomes$create(RandomState randomState, BiomeSource biomeSource, long levelSeed,
			ChunkPos origin, long concentricRingsSeed, List<Holder<StructureSet>> structureSets) {
		throw new AssertionError();
	}
}
