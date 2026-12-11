package com.customized.biomes.mod;

import com.customized.biomes.mod.mixin.LocalMobCapAccessor;
import com.customized.biomes.mod.mixin.MobCountsAccessor;
import com.customized.biomes.mod.mixin.NaturalSpawnerAccessor;
import com.customized.biomes.mod.mixin.SpawnStateAccessor;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.Reference2FloatOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.Weighted;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.village.VillageSiege;
import net.minecraft.world.entity.npc.CatSpawner;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTraderSpawner;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.CustomSpawner;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.PatrolSpawner;
import net.minecraft.world.level.levelgen.PhantomSpawner;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Cuántos mobs de cada tipo aparecen de forma natural en una dimensión, en % de lo normal (0 a 1000).
 *
 * El juego llena un cupo por categoría (70 monstruos por jugador, 10 animales...), así que cambiar solo
 * la probabilidad de cada mob repartiría el mismo total de otra forma. Por eso se cambian tres cosas:
 * la probabilidad de elegir cada mob, el número de intentos y el cupo. Para el cupo, un mob al 400 %
 * ocupa de media un cuarto de plaza, y los que están por debajo de 100 % reducen las plazas disponibles.
 */
public final class MobRates {
	public static final int NONE = 0;
	public static final int NORMAL = 100;
	public static final int MAX = 10000;
	/** Por encima, es experimental: puede hacer el juego injugable. */
	public static final int SAFE_MAX = 1000;
	/** Los intentos por chunk no pasan de este número, para no gastar demasiado aunque el porcentaje sea enorme. */
	private static final int MAX_ATTEMPTS = 10;
	/** Vienen con la aldea al generarse (StructureTemplateMixin). */
	public static final Set<EntityType<?>> COME_WITH_VILLAGES = Set.of(EntityTypes.VILLAGER, EntityTypes.IRON_GOLEM);
	public static final MobRates ALL_NORMAL = new MobRates(Map.of());
	public static final Codec<MobRates> CODEC =
			Codec.unboundedMap(Identifier.CODEC, Codec.intRange(NONE, MAX)).xmap(MobRates::new, MobRates::percentages);

	private static final int CHUNKS_PER_CAP = 17 * 17; // el cupo del juego es por cada 289 chunks

	private final Map<Identifier, Integer> percentages;
	private final Reference2FloatOpenHashMap<EntityType<?>> factors = new Reference2FloatOpenHashMap<>();
	private final float highest;

	/** Los que falten, o los de mods que ya no estén, quedan como siempre. */
	public MobRates(Map<Identifier, Integer> percentages) {
		Map<Identifier, Integer> changed = new HashMap<>(percentages);
		changed.values().removeIf(percentage -> percentage == NORMAL);
		this.percentages = Map.copyOf(changed);
		this.factors.defaultReturnValue(1);
		float max = 1;
		for (Map.Entry<Identifier, Integer> entry : changed.entrySet()) {
			float factor = entry.getValue() / (float) NORMAL;
			BuiltInRegistries.ENTITY_TYPE.getOptional(entry.getKey()).ifPresent(type -> factors.put(type, factor));
			max = Math.max(max, factor);
		}
		this.highest = max;
	}

	public static MobRates of(ChunkGenerator generator) {
		return generator instanceof CustomStructures custom ? custom.customizedBiomes$mobRates() : ALL_NORMAL;
	}

	public static MobRates of(ServerLevel level) {
		return of(level.getChunkSource().getGenerator());
	}

	/** Solo los que no son normales. */
	public Map<Identifier, Integer> percentages() {
		return percentages;
	}

	public boolean isNormal() {
		return percentages.isEmpty();
	}

	public static Component name(Identifier id) {
		return Component.translatableWithFallback(id.toLanguageKey("entity"), id.toString());
	}

	public static Component percentageText(int percentage) {
		return Component.literal(percentage + "%");
	}

	/** 1 = lo normal. */
	public float factor(EntityType<?> type) {
		return factors.getFloat(type);
	}

	/** Cuántos mobs habrá en total con esta lista respecto a lo normal. Con limit, ninguno cuenta por más de 1. */
	private float share(WeightedList<SpawnerData> mobs, boolean limit) {
		float normal = 0;
		float changed = 0;
		for (Weighted<SpawnerData> mob : mobs.unwrap()) {
			float factor = factor(mob.value().type());
			normal += mob.weight();
			changed += mob.weight() * (limit ? Math.min(factor, 1) : factor);
		}
		return normal == 0 ? 0 : changed / normal;
	}

	/** Elige un mob de la lista del juego con las probabilidades cambiadas. */
	public Optional<SpawnerData> pick(WeightedList<SpawnerData> mobs, RandomSource random) {
		float total = 0;
		for (Weighted<SpawnerData> mob : mobs.unwrap()) total += mob.weight() * factor(mob.value().type());
		float selection = random.nextFloat() * total;
		SpawnerData last = null;
		for (Weighted<SpawnerData> mob : mobs.unwrap()) {
			float weight = mob.weight() * factor(mob.value().type());
			if (weight <= 0) continue;
			last = mob.value();
			selection -= weight;
			if (selection < 0) break;
		}
		return Optional.ofNullable(last);
	}

	/** Probabilidad de que un chunk nuevo tenga otro grupo de animales, para que de media haya los pedidos. */
	public float chunkGenerationProbability(float normal, WeightedList<SpawnerData> mobs) {
		float share = share(mobs, false);
		return share <= 0 ? 0 : share * normal / (1 - normal + share * normal);
	}

	/** Si el mob ocupa plaza en el cupo. Depende de su UUID, así que siempre da lo mismo para el mismo mob. */
	public boolean takesPlace(Entity entity) {
		float factor = factor(entity.getType());
		if (factor <= 1) return true;
		float unit = (entity.getUUID().getLeastSignificantBits() & 0xFFFFFF) / (float) 0x1000000;
		return unit * factor < 1;
	}

	/** Algunos biomas del Nether limitan además la densidad: los mobs reducidos deben "pesar" más en ese límite. */
	public double charge(EntityType<?> type, double normal) {
		float factor = factor(type);
		return factor > 0 && factor < 1 ? normal / factor : normal;
	}

	/** Sustituye al único intento por categoría y chunk del juego. */
	public void spawn(MobCategory category, ServerLevel level, LevelChunk chunk, NaturalSpawner.SpawnState state,
			NaturalSpawner.SpawnPredicate test, NaturalSpawner.AfterSpawnCallback afterSpawn) {
		int attempts = Math.min(Mth.ceil(highest), MAX_ATTEMPTS);
		for (int i = 0; i < attempts; i++) {
			float chance = level.getRandom().nextFloat() * attempts;
			if (chance >= highest) continue;
			BlockPos start = NaturalSpawnerAccessor.customizedBiomes$randomPos(level, chunk);
			if (start.getY() < level.getMinY() + 1) continue;
			WeightedList<SpawnerData> mobs = NaturalSpawnerAccessor.customizedBiomes$mobsAt(
					level, level.structureManager(), level.getChunkSource().getGenerator(), category, start);
			if (chance >= share(mobs, false)) continue;
			float places = share(mobs, true);
			if (!hasRoom(state, category, chunk.getPos(), places)) continue;
			// Con el cupo reducido se comprueba también mob a mob: si no, un solo grupo de 4 ya se pasaría.
			NaturalSpawner.SpawnPredicate limited = places >= 1 ? test : (type, where, pos, in) ->
					hasRoom(state, category, chunk.getPos(), places) && test.test(type, where, pos, in);
			NaturalSpawner.spawnCategoryForPosition(category, level, chunk, start, limited, afterSpawn);
		}
	}

	/** Los dos cupos del juego (el de la dimensión y el de cada jugador cercano), multiplicados por places. */
	private static boolean hasRoom(NaturalSpawner.SpawnState state, MobCategory category, ChunkPos chunk, float places) {
		float max = category.getMaxInstancesPerChunk() * places;
		if (state.getMobCategoryCounts().getInt(category) >= max * state.getSpawnableChunkCount() / CHUNKS_PER_CAP) return false;
		LocalMobCapAccessor local = (LocalMobCapAccessor) ((SpawnStateAccessor) state).customizedBiomes$localCap();
		for (ServerPlayer player : local.customizedBiomes$playersNear(chunk)) {
			Object counts = local.customizedBiomes$counts().get(player);
			if (counts == null || ((MobCountsAccessor) counts).customizedBiomes$counts().getOrDefault(category, 0) < max) return true;
		}
		return false;
	}

	/** Los que no usan el sistema general: fantasmas, patrullas, gatos de aldea, asedios y vendedores ambulantes. */
	public static @Nullable EntityType<?> mobOf(CustomSpawner spawner) {
		return switch (spawner) {
			case PhantomSpawner ignored -> EntityTypes.PHANTOM;
			case PatrolSpawner ignored -> EntityTypes.PILLAGER;
			case CatSpawner ignored -> EntityTypes.CAT;
			case WanderingTraderSpawner ignored -> EntityTypes.WANDERING_TRADER;
			case VillageSiege ignored -> EntityTypes.ZOMBIE;
			default -> null;
		};
	}

	/** Cuántas veces avanza en este tick el reloj de uno de esos sistemas. */
	public int ticks(CustomSpawner spawner, RandomSource random) {
		EntityType<?> type = mobOf(spawner);
		if (type == null) return 1;
		// Los asedios van por la hora del día: se cambia su número de zombis (VillageSiegeMixin).
		if (spawner instanceof VillageSiege) return factor(type) > 0 ? 1 : 0;
		return copies(type, random);
	}

	/** Cuántos poner en lugar de uno: de media, el porcentaje / 100. */
	public int copies(EntityType<?> type, RandomSource random) {
		float factor = factor(type);
		int whole = Mth.floor(factor);
		return factor > whole && random.nextFloat() < factor - whole ? whole + 1 : whole;
	}
}
