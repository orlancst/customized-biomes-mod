package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.CustomStructures;
import com.customized.biomes.mod.CustomizedBiomesMod;
import com.customized.biomes.mod.MobRates;
import com.customized.biomes.mod.StructureLevels;
import com.customized.biomes.mod.StructureLoot;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Map;
import java.util.Optional;

/** Guarda en el mundo la frecuencia y el botín de las estructuras y las apariciones de mobs, junto al generador de cada dimensión. */
@Mixin(NoiseBasedChunkGenerator.class)
public class NoiseBasedChunkGeneratorMixin implements CustomStructures {
	@Unique
	private Map<Identifier, Integer> customizedBiomes$levels = Map.of();
	@Unique
	private Map<Identifier, Integer> customizedBiomes$loot = Map.of();
	@Unique
	private MobRates customizedBiomes$mobs = MobRates.ALL_NORMAL;

	@Override
	public Map<Identifier, Integer> customizedBiomes$structureLevels() {
		return customizedBiomes$levels;
	}

	@Override
	public void customizedBiomes$setStructureLevels(Map<Identifier, Integer> levels) {
		customizedBiomes$levels = Map.copyOf(levels);
	}

	@Override
	public Map<Identifier, Integer> customizedBiomes$lootLevels() {
		return customizedBiomes$loot;
	}

	@Override
	public void customizedBiomes$setLootLevels(Map<Identifier, Integer> levels) {
		customizedBiomes$loot = Map.copyOf(levels);
	}

	@Override
	public MobRates customizedBiomes$mobRates() {
		return customizedBiomes$mobs;
	}

	@Override
	public void customizedBiomes$setMobRates(MobRates rates) {
		customizedBiomes$mobs = rates;
	}

	/** Añade campos opcionales: los mundos que no lo usan se guardan igual que siempre. */
	@ModifyExpressionValue(
			method = "<clinit>",
			at = @At(value = "INVOKE", target = "Lcom/mojang/serialization/codecs/RecordCodecBuilder;mapCodec(Ljava/util/function/Function;)Lcom/mojang/serialization/MapCodec;")
	)
	private static MapCodec<NoiseBasedChunkGenerator> customizedBiomes$addLevels(MapCodec<NoiseBasedChunkGenerator> original) {
		return RecordCodecBuilder.mapCodec(i -> i.group(
				original.forGetter(generator -> generator),
				StructureLevels.CODEC.optionalFieldOf(CustomizedBiomesMod.MOD_ID + ":structures", Map.of())
						.forGetter(generator -> CustomStructures.of(generator)),
				StructureLoot.CODEC.optionalFieldOf(CustomizedBiomesMod.MOD_ID + ":loot", Map.of())
						.forGetter(generator -> CustomStructures.lootOf(generator)),
				MobRates.CODEC.optionalFieldOf(CustomizedBiomesMod.MOD_ID + ":mobs").forGetter(generator -> {
					MobRates rates = MobRates.of(generator);
					return rates.isNormal() ? Optional.empty() : Optional.of(rates);
				})
		).apply(i, i.stable((generator, levels, loot, mobs) -> {
			CustomStructures custom = (CustomStructures) (Object) generator;
			custom.customizedBiomes$setStructureLevels(levels);
			custom.customizedBiomes$setLootLevels(loot);
			custom.customizedBiomes$setMobRates(mobs.orElse(MobRates.ALL_NORMAL));
			return generator;
		})));
	}
}
