package com.customized.biomes.mod;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Cantidad de botín en los cofres de cada estructura, de 1 (escaso) a 5 (muy abundante). El 3 es la del juego.
 * Los cofres se llenan al abrirlos por primera vez; entonces se mira en qué estructura están.
 */
public final class StructureLoot {
	public static final int MIN = 1;
	public static final int NORMAL = 3;
	public static final int MAX = 5;

	public static final Codec<Map<Identifier, Integer>> CODEC = Codec.unboundedMap(Identifier.CODEC, Codec.intRange(MIN, MAX));

	/** Estructuras del juego sin ningún cofre. De las de otros mods no se sabe, así que se ofrecen todas. */
	private static final Set<Identifier> WITHOUT_CHESTS = Set.of(
			Identifier.withDefaultNamespace("swamp_huts"),
			Identifier.withDefaultNamespace("ocean_monuments"),
			Identifier.withDefaultNamespace("trail_ruins"),
			Identifier.withDefaultNamespace("nether_fossils"));

	private StructureLoot() {
	}

	public static boolean hasChests(Identifier group) {
		return !WITHOUT_CHESTS.contains(group);
	}

	/** Nivel de botín de la estructura que hay en esa posición, o el normal si no hay ninguna. */
	public static int levelAt(ServerLevel level, BlockPos pos) {
		Map<Identifier, Integer> loot = CustomStructures.lootOf(level.getChunkSource().getGenerator());
		if (loot.isEmpty()) return NORMAL;
		return groupAt(level, pos).map(group -> loot.getOrDefault(group, NORMAL)).orElse(NORMAL);
	}

	/**
	 * La estructura con cofres a la que pertenece esa posición. Si no está dentro de ninguna pieza, la más
	 * cercana en vertical: algunas (pirámides, templos) guardan los cofres por debajo de sus límites.
	 */
	public static Optional<Identifier> groupAt(ServerLevel level, BlockPos pos) {
		StructureManager manager = level.structureManager();
		Optional<Identifier> closest = Optional.empty();
		int closestDistance = Integer.MAX_VALUE;
		for (var entry : manager.getAllStructuresAt(pos).entrySet()) {
			List<StructureStart> starts = new ArrayList<>();
			manager.fillStartsForStructure(entry.getKey(), entry.getValue(), starts::add);
			int distance = starts.stream().mapToInt(start -> verticalDistance(start, pos)).min().orElse(Integer.MAX_VALUE);
			if (distance >= closestDistance) continue;
			Optional<Identifier> group = groupOf(level, entry.getKey()).filter(StructureLoot::hasChests);
			if (group.isEmpty()) continue;
			closest = group;
			closestDistance = distance;
		}
		return closest;
	}

	/** 0 si está dentro de una pieza; MAX_VALUE si ninguna queda encima ni debajo. */
	private static int verticalDistance(StructureStart start, BlockPos pos) {
		int closest = Integer.MAX_VALUE;
		for (StructurePiece piece : start.getPieces()) {
			BoundingBox box = piece.getBoundingBox();
			if (!box.isInside(pos.getX(), box.minY(), pos.getZ())) continue;
			closest = Math.min(closest, Math.max(0, Math.max(box.minY() - pos.getY(), pos.getY() - box.maxY())));
		}
		return closest;
	}

	private static Optional<Identifier> groupOf(ServerLevel level, Structure structure) {
		return level.registryAccess().lookupOrThrow(Registries.STRUCTURE_SET).listElements()
				.flatMap(set -> StructureLevels.groups(set).stream())
				.filter(group -> group.structures().stream().anyMatch(entry -> entry.structure().value() == structure))
				.map(StructureLevels.Group::id)
				.findFirst();
	}

	/** Objetos del cofre para ese nivel. roll saca una tirada normal; freeSlots son los huecos del cofre. */
	public static List<ItemStack> roll(int level, int freeSlots, RandomSource random, Supplier<List<ItemStack>> roll) {
		return switch (level) {
			case 1 -> reduce(roll.get(), 0.25F, random);
			case 2 -> reduce(roll.get(), 0.5F, random);
			case 4 -> combine(2, freeSlots, random, roll);
			case 5 -> combine(3, freeSlots, random, roll);
			default -> roll.get();
		};
	}

	/** Cada objeto se queda con esa probabilidad, pero nunca deja vacío un cofre que tenía algo. */
	private static List<ItemStack> reduce(List<ItemStack> items, float chance, RandomSource random) {
		List<ItemStack> original = items.stream().filter(item -> !item.isEmpty()).toList();
		List<ItemStack> result = new ArrayList<>();
		for (ItemStack item : original) {
			int count = 0;
			for (int i = 0; i < item.getCount(); i++) {
				if (random.nextFloat() < chance) count++;
			}
			if (count > 0) result.add(item.copyWithCount(count));
		}
		if (result.isEmpty() && !original.isEmpty()) {
			result.add(original.get(random.nextInt(original.size())).copyWithCount(1));
		}
		return result;
	}

	/** Suma varias tiradas, juntando los objetos iguales para que quepan. */
	private static List<ItemStack> combine(int rolls, int freeSlots, RandomSource random, Supplier<List<ItemStack>> roll) {
		List<ItemStack> result = new ArrayList<>();
		for (int i = 0; i < rolls; i++) {
			for (ItemStack item : roll.get()) {
				ItemStack rest = item.copy();
				for (ItemStack other : result) {
					if (rest.isEmpty()) break;
					if (!ItemStack.isSameItemSameComponents(other, rest)) continue;
					int moved = Math.min(rest.getCount(), other.getMaxStackSize() - other.getCount());
					if (moved <= 0) continue;
					other.grow(moved);
					rest.shrink(moved);
				}
				if (!rest.isEmpty()) result.add(rest);
			}
		}
		while (result.size() > freeSlots) result.remove(random.nextInt(result.size()));
		return result;
	}

	/** "4: Mucho". */
	public static Component levelName(int level) {
		return ModText.tr("loot_level." + CustomizedBiomesMod.MOD_ID + "." + level);
	}
}
