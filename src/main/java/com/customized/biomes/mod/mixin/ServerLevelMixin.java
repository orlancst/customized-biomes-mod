package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.MobRates;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.CustomSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fantasmas, patrullas, gatos y vendedores ambulantes: su reloj va más rápido o más lento. */
@Mixin(ServerLevel.class)
public class ServerLevelMixin {
	@WrapOperation(
			method = "tickCustomSpawners",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/CustomSpawner;tick(Lnet/minecraft/server/level/ServerLevel;Z)V")
	)
	private void customizedBiomes$tickSpawner(CustomSpawner spawner, ServerLevel level, boolean spawnEnemies, Operation<Void> original) {
		MobRates rates = MobRates.of(level);
		int ticks = rates.isNormal() ? 1 : rates.ticks(spawner, level.getRandom());
		for (int i = 0; i < ticks; i++) original.call(spawner, level, spawnEnemies);
	}
}
