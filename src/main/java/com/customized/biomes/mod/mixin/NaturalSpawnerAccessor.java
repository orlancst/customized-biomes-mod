package com.customized.biomes.mod.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(NaturalSpawner.class)
public interface NaturalSpawnerAccessor {
	@Invoker("getRandomPosWithin")
	static BlockPos customizedBiomes$randomPos(Level level, LevelChunk chunk) {
		throw new AssertionError();
	}

	@Invoker("mobsAt")
	static WeightedList<MobSpawnSettings.SpawnerData> customizedBiomes$mobsAt(ServerLevel level, StructureManager structures,
			ChunkGenerator generator, MobCategory category, BlockPos pos) {
		throw new AssertionError();
	}
}
