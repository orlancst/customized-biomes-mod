package com.customized.biomes.mod.mixin;

import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

import java.util.Optional;

/** Da acceso a datos de la colocación de estructuras que el juego mantiene protegidos. */
@Mixin(AbstractSpreadingStructurePlacement.class)
public interface SpreadingPlacementAccessor {
	@Invoker("frequencyReductionMethod")
	AbstractSpreadingStructurePlacement.FrequencyReductionMethod customizedBiomes$frequencyReductionMethod();

	@Invoker("frequency")
	float customizedBiomes$frequency();

	@Invoker("salt")
	int customizedBiomes$salt();

	@Invoker("exclusionZone")
	Optional<AbstractSpreadingStructurePlacement.ExclusionZone> customizedBiomes$exclusionZone();
}
