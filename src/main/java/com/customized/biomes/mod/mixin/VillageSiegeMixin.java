package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.MobRates;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.village.VillageSiege;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Los 20 zombis de un asedio a una aldea siguen el porcentaje de los zombis. */
@Mixin(VillageSiege.class)
public class VillageSiegeMixin {
	@ModifyExpressionValue(method = "tryToSetupSiege", at = @At(value = "CONSTANT", args = "intValue=20"))
	private int customizedBiomes$zombies(int zombies, @Local(argsOnly = true) ServerLevel level) {
		return Math.round(zombies * MobRates.of(level).factor(EntityTypes.ZOMBIE));
	}
}
