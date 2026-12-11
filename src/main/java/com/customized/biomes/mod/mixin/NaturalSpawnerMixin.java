package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.MobRates;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.Optional;

/** Aplica MobRates a las apariciones naturales. Con todo a lo normal, el juego hace lo de siempre. */
@Mixin(NaturalSpawner.class)
public class NaturalSpawnerMixin {
	private static final String GET_RANDOM =
			"Lnet/minecraft/util/random/WeightedList;getRandom(Lnet/minecraft/util/RandomSource;)Ljava/util/Optional;";

	@WrapOperation(
			method = "spawnForChunk",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/NaturalSpawner;spawnCategoryForChunk(Lnet/minecraft/world/entity/MobCategory;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/chunk/LevelChunk;Lnet/minecraft/world/level/NaturalSpawner$SpawnPredicate;Lnet/minecraft/world/level/NaturalSpawner$AfterSpawnCallback;)V")
	)
	private static void customizedBiomes$spawn(MobCategory category, ServerLevel level, LevelChunk chunk, NaturalSpawner.SpawnPredicate test,
			NaturalSpawner.AfterSpawnCallback afterSpawn, Operation<Void> original, @Local(argsOnly = true) NaturalSpawner.SpawnState state) {
		MobRates rates = MobRates.of(level);
		if (rates.isNormal()) original.call(category, level, chunk, test, afterSpawn);
		else rates.spawn(category, level, chunk, state, test, afterSpawn);
	}

	@WrapOperation(method = "getRandomSpawnMobAt", at = @At(value = "INVOKE", target = GET_RANDOM))
	private static Optional<SpawnerData> customizedBiomes$pick(WeightedList<SpawnerData> mobs, RandomSource random,
			Operation<Optional<SpawnerData>> original, @Local(argsOnly = true) ServerLevel level) {
		MobRates rates = MobRates.of(level);
		return rates.isNormal() ? original.call(mobs, random) : rates.pick(mobs, random);
	}

	/** El juego no cuenta los de la categoría MISC. */
	@ModifyExpressionValue(
			method = "createState",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;getCategory()Lnet/minecraft/world/entity/MobCategory;")
	)
	private static MobCategory customizedBiomes$count(MobCategory category, @Local(argsOnly = true) ServerLevel level, @Local Entity entity) {
		return MobRates.of(level).takesPlace(entity) ? category : MobCategory.MISC;
	}

	@ModifyExpressionValue(
			method = "lambda$createState$0",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/biome/MobSpawnSettings$MobSpawnCost;charge()D")
	)
	private static double customizedBiomes$charge(double charge, @Local(argsOnly = true) ServerLevel level, @Local(argsOnly = true) Entity entity) {
		return MobRates.of(level).charge(entity.getType(), charge);
	}

	/** Animales que nacen con el terreno. */
	@ModifyVariable(method = "spawnMobsForChunkGeneration", at = @At("STORE"), ordinal = 0)
	private static float customizedBiomes$chunkProbability(float probability, @Local(argsOnly = true) ServerLevelAccessor level,
			@Local WeightedList<SpawnerData> mobs) {
		MobRates rates = MobRates.of(level.getLevel());
		return rates.isNormal() ? probability : rates.chunkGenerationProbability(probability, mobs);
	}

	@WrapOperation(method = "spawnMobsForChunkGeneration", at = @At(value = "INVOKE", target = GET_RANDOM))
	private static Optional<SpawnerData> customizedBiomes$pickForChunk(WeightedList<SpawnerData> mobs, RandomSource random,
			Operation<Optional<SpawnerData>> original, @Local(argsOnly = true) ServerLevelAccessor level) {
		MobRates rates = MobRates.of(level.getLevel());
		return rates.isNormal() ? original.call(mobs, random) : rates.pick(mobs, random);
	}
}
