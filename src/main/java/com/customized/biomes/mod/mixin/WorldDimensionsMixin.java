package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.WeightedBiomeSource;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.WorldDimensions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Evita el aviso de "ajustes experimentales" por personalizar el Nether o el End, que además
 * propondría hacer una copia de seguridad cada vez que se abre el mundo.
 */
@Mixin(WorldDimensions.class)
public class WorldDimensionsMixin {
	@Inject(method = "isVanillaLike", at = @At("HEAD"), cancellable = true)
	private static void customizedBiomes$treatAsStable(ResourceKey<LevelStem> key, LevelStem dimension, CallbackInfoReturnable<Boolean> info) {
		if (dimension.generator().getBiomeSource() instanceof WeightedBiomeSource) info.setReturnValue(true);
	}
}
