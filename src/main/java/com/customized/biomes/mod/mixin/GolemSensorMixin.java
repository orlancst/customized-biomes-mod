package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.MobRates;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.GolemSensor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Con más de 100 %, un aldeano no se da por protegido hasta ver tantos gólems como indique el porcentaje (200 % = 2). */
@Mixin(GolemSensor.class)
public class GolemSensorMixin {
	@Inject(method = "checkForNearbyGolem", at = @At("HEAD"), cancellable = true)
	private static void customizedBiomes$countGolems(LivingEntity body, CallbackInfo info) {
		if (!(body.level() instanceof ServerLevel level)) return;
		float factor = MobRates.of(level).factor(EntityTypes.IRON_GOLEM);
		if (factor <= 1) return;
		info.cancel();
		long golems = body.getBrain().getMemory(MemoryModuleType.NEAREST_LIVING_ENTITIES).orElse(List.of()).stream()
				.filter(entity -> entity.is(EntityTypes.IRON_GOLEM)).count();
		if (golems >= Math.round(factor)) GolemSensor.golemDetected(body);
	}
}
