package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.MobRates;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.SpawnUtil;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.villager.Villager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/** Gólems de hierro: por debajo de 100 % los aldeanos los invocan menos veces; por encima, toleran más a la vez (GolemSensorMixin). */
@Mixin(Villager.class)
public class VillagerMixin {
	@WrapOperation(
			method = "spawnGolemIfNeeded",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/util/SpawnUtil;trySpawnMob(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/entity/EntitySpawnReason;Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/core/BlockPos;IIILnet/minecraft/util/SpawnUtil$Strategy;Z)Ljava/util/Optional;")
	)
	private Optional<?> customizedBiomes$golem(EntityType<?> type, EntitySpawnReason reason, ServerLevel level, BlockPos start, int attempts,
			int rangeXZ, int rangeY, SpawnUtil.Strategy strategy, boolean collisions, Operation<Optional<?>> original) {
		float factor = MobRates.of(level).factor(EntityTypes.IRON_GOLEM);
		if (factor < 1 && level.getRandom().nextFloat() >= factor) return Optional.empty();
		return original.call(type, reason, level, start, attempts, rangeXZ, rangeY, strategy, collisions);
	}

	/** Tras invocar uno, el juego hace que no quieran otro en un rato; con más de 100 % eso lo decide GolemSensorMixin. */
	@WrapOperation(method = "spawnGolemIfNeeded", at = @At(value = "INVOKE", target = "Ljava/util/List;forEach(Ljava/util/function/Consumer;)V"))
	private void customizedBiomes$golemDetected(List<?> villagers, Consumer<?> action, Operation<Void> original) {
		Villager self = (Villager) (Object) this;
		if (MobRates.of((ServerLevel) self.level()).factor(EntityTypes.IRON_GOLEM) <= 1) original.call(villagers, action);
	}
}
