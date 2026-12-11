package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.IslandTerrain;
import com.customized.biomes.mod.WeightedBiomeSource;
import net.minecraft.core.HolderGetter;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseRouter;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctionCompiler;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Cambia el relieve en los mundos de islas. Todas las fórmulas del terreno pasan por getSampler. */
@Mixin(RandomState.class)
public class RandomStateMixin {
	@Shadow
	@Final
	private DensityFunctionCompiler densityFunctionCompiler;

	@Shadow
	@Final
	private NoiseRouter router;

	@Unique
	private IslandTerrain customizedBiomes$islands; // null en los demás mundos
	@Unique
	private final Map<DensityFunction, DensitySampler> customizedBiomes$samplers = new ConcurrentHashMap<>();

	@Inject(method = "createForGenerator", at = @At("RETURN"))
	private static void customizedBiomes$setIslands(HolderGetter<NormalNoise> noises, long seed, ChunkGenerator generator,
			LevelHeightAccessor heightAccessor, CallbackInfoReturnable<RandomState> info) {
		if (generator.getBiomeSource() instanceof WeightedBiomeSource source && source.islands()) {
			((RandomStateMixin) (Object) info.getReturnValue()).customizedBiomes$islands = source.islandTerrain();
		}
	}

	@Inject(method = "getSampler", at = @At("HEAD"), cancellable = true)
	private void customizedBiomes$useIslands(DensityFunction function, CallbackInfoReturnable<DensitySampler> info) {
		IslandTerrain islands = customizedBiomes$islands;
		if (islands != null) {
			info.setReturnValue(customizedBiomes$samplers.computeIfAbsent(function,
					key -> densityFunctionCompiler.getSampler(islands.applyTo(key, router.continents()))));
		}
	}
}
