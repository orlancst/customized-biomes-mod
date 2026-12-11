package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.MobRates;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.CatSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** El juego para a los 5 gatos por aldea: ese límite también sigue el porcentaje. */
@Mixin(CatSpawner.class)
public class CatSpawnerMixin {
	@ModifyExpressionValue(method = "spawnInVillage", at = @At(value = "INVOKE", target = "Ljava/util/List;size()I"))
	private int customizedBiomes$countCats(int cats, @Local(argsOnly = true) ServerLevel level) {
		return (int) (cats / MobRates.of(level).factor(EntityTypes.CAT));
	}
}
