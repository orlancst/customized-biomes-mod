package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.CustomStructures;
import com.customized.biomes.mod.StructureLevels;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

/** Cambia qué estructuras aparecen y cada cuánto. Sin cambios en la dimensión, no toca nada. */
@Mixin(ChunkGenerator.class)
public class ChunkGeneratorMixin {
	@Shadow
	@Final
	protected BiomeSource biomeSource;

	@Inject(method = "createState", at = @At("HEAD"), cancellable = true)
	private void customizedBiomes$useLevels(HolderLookup<StructureSet> structureSets, RandomState randomState, long seed,
			CallbackInfoReturnable<ChunkGeneratorStructureState> info) {
		ChunkGenerator generator = (ChunkGenerator) (Object) this;
		Map<Identifier, Integer> levels = CustomStructures.of(generator);
		if (levels.isEmpty()) return;
		info.setReturnValue(StructureStateAccessor.customizedBiomes$create(randomState, biomeSource, seed, generator.getOrigin(randomState), seed,
				StructureLevels.apply(structureSets, biomeSource.possibleBiomes(), levels)));
	}
}
