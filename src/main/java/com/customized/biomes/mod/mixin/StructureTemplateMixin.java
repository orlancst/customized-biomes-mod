package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.MobRates;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.UUID;

/** Los aldeanos y gólems que vienen con las aldeas: se quitan o se ponen copias según su porcentaje. */
@Mixin(StructureTemplate.class)
public class StructureTemplateMixin {
	@WrapOperation(
			method = "lambda$placeEntities$0",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/ServerLevelAccessor;addFreshEntityWithPassengers(Lnet/minecraft/world/entity/Entity;)V")
	)
	private static void customizedBiomes$copies(ServerLevelAccessor level, Entity entity, Operation<Void> original) {
		MobRates rates = MobRates.of(level.getLevel());
		if (rates.isNormal() || !MobRates.COME_WITH_VILLAGES.contains(entity.getType())) {
			original.call(level, entity);
			return;
		}
		int copies = rates.copies(entity.getType(), level.getRandom());
		if (copies == 0) return; // no se añade al mundo
		original.call(level, entity);
		for (int i = 1; i < copies; i++) {
			Entity copy = entity.getType().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
			if (copy == null) return;
			copy.restoreFrom(entity);
			copy.setUUID(UUID.randomUUID());
			original.call(level, copy);
		}
	}
}
