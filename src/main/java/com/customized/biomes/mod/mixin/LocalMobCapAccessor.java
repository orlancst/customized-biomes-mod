package com.customized.biomes.mod.mixin;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LocalMobCapCalculator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.List;
import java.util.Map;

@Mixin(LocalMobCapCalculator.class)
public interface LocalMobCapAccessor {
	@Invoker("getPlayersNear")
	List<ServerPlayer> customizedBiomes$playersNear(ChunkPos pos);

	/** Los valores son de una clase privada del juego; se leen con MobCountsAccessor. */
	@Accessor("playerMobCounts")
	Map<ServerPlayer, ?> customizedBiomes$counts();
}
