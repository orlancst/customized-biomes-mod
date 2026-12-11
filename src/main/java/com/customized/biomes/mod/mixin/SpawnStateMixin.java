package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.MobRates;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** Cuenta los mobs recién aparecidos igual que NaturalSpawnerMixin cuenta los que ya estaban. */
@Mixin(NaturalSpawner.SpawnState.class)
public class SpawnStateMixin {
	@ModifyExpressionValue(
			method = "afterSpawn",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/EntityType;getCategory()Lnet/minecraft/world/entity/MobCategory;")
	)
	private MobCategory customizedBiomes$count(MobCategory category, @Local(argsOnly = true) Mob mob) {
		return MobRates.of((ServerLevel) mob.level()).takesPlace(mob) ? category : MobCategory.MISC;
	}

	@ModifyArg(
			method = "afterSpawn",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/PotentialCalculator;addCharge(Lnet/minecraft/core/BlockPos;D)V")
	)
	private double customizedBiomes$charge(double charge, @Local(argsOnly = true) Mob mob) {
		MobRates rates = MobRates.of((ServerLevel) mob.level());
		return rates.takesPlace(mob) ? rates.charge(mob.getType(), charge) : 0;
	}
}
