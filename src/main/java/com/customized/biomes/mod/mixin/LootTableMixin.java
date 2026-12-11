package com.customized.biomes.mod.mixin;

import com.customized.biomes.mod.StructureLoot;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.Optional;

/** Cambia la cantidad de botín de los cofres (también barriles y vagonetas) según su estructura. */
@Mixin(LootTable.class)
public class LootTableMixin {
	@Shadow
	@Final
	private Optional<Identifier> randomSequence;

	@WrapOperation(
			method = "fill",
			at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootContext;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;")
	)
	private ObjectArrayList<ItemStack> customizedBiomes$scaleLoot(LootTable table, LootContext context,
			Operation<ObjectArrayList<ItemStack>> original, @Local(argsOnly = true) Container container) {
		Vec3 origin = context.getOptional(LootContextParams.ORIGIN);
		// Ni trampas ni vasijas (un solo hueco). Las mazmorras no son estructuras, aunque toquen una.
		if (origin == null || container instanceof DispenserBlockEntity || container.getContainerSize() <= 1
				|| randomSequence.filter(BuiltInLootTables.SIMPLE_DUNGEON.identifier()::equals).isPresent()) {
			return original.call(table, context);
		}
		int level = StructureLoot.levelAt(context.getLevel(), BlockPos.containing(origin));
		if (level == StructureLoot.NORMAL) return original.call(table, context);
		int freeSlots = 0;
		for (int i = 0; i < container.getContainerSize(); i++) {
			if (container.getItem(i).isEmpty()) freeSlots++;
		}
		return new ObjectArrayList<>(StructureLoot.roll(level, freeSlots, context.getRandom(), () -> original.call(table, context)));
	}
}
