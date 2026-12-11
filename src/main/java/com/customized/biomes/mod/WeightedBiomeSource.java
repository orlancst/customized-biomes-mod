package com.customized.biomes.mod;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.google.common.base.Suppliers;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.NoiseBiomeResolver;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;

import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static com.customized.biomes.mod.SmoothNoise.hash;
import static com.customized.biomes.mod.SmoothNoise.mix;
import static com.customized.biomes.mod.SmoothNoise.unit;

public class WeightedBiomeSource extends BiomeSource {

    public static final int DEFAULT_CELL_SIZE = 256;

    public record Entry(Holder<Biome> biome, int weight) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Biome.CODEC.fieldOf("biome").forGetter(Entry::biome),
                Codec.intRange(0, 10000).fieldOf("weight").forGetter(Entry::weight)
        ).apply(i, Entry::new));
    }

    public static final MapCodec<WeightedBiomeSource> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Entry.CODEC.listOf().fieldOf("biomes").forGetter(s -> s.entries),
            Codec.intRange(16, 4096).optionalFieldOf("cell_size", DEFAULT_CELL_SIZE).forGetter(s -> s.cellSize),
            Biome.CODEC.optionalFieldOf("center_biome").forGetter(s -> s.centerBiome),
            Codec.BOOL.optionalFieldOf("islands", false).forGetter(s -> s.islands),
            Entry.CODEC.listOf().optionalFieldOf("caves", List.of()).forGetter(s -> s.caves)
    ).apply(i, WeightedBiomeSource::new));

    private record CachedSeed(DensitySampler temperature, DensitySampler erosion, long seed) {}

    // cave es null si bajo esa columna no hay ninguna cueva elegida.
    private record Column(int x, int z, Holder<Biome> biome, @Nullable Holder<Biome> cave) {}

    // Deformación de las fronteras, en proporción al tamaño de celda.
    private static final double WARP_STRENGTH = 0.55;   // 0 = fronteras rectas
    private static final double WARP_ROUGHNESS = 0.45;  // cuánto pesan los detalles pequeños
    private static final int WARP_SMALLEST_DETAIL = 4;  // en unidades de bioma (4 bloques)

    // Profundidad desde la que empiezan los biomas de cueva, la misma que en el juego normal:
    // 0 = superficie del terreno y 1 = 128 bloques más abajo, así que son unos 13 bloques.
    private static final float CAVE_DEPTH = 0.1F;

    private final List<Entry> entries;
    private final List<Entry> caves; // solo bajo tierra; su peso es la parte del mapa que ocupan, en centésimas
    private final int cellSize;      // en bloques
    private final Optional<Holder<Biome>> centerBiome; // fijo alrededor de 0,0 (la isla del dragón en el End)
    private final int cellQuarts;    // en unidades de bioma (4 bloques)
    private final boolean islands;   // el relieve es un mar con islas y cada bioma va en su sitio
    private final Supplier<Groups> groups = Suppliers.memoize(this::createGroups);
    private volatile CachedSeed cached;

    public WeightedBiomeSource(List<Entry> entries, int cellSize, Optional<Holder<Biome>> centerBiome, boolean islands, List<Entry> caves) {
        this.entries = List.copyOf(entries);
        this.cellSize = cellSize;
        this.centerBiome = centerBiome;
        this.islands = islands;
        this.caves = List.copyOf(caves);
        this.cellQuarts = Math.max(1, cellSize >> 2);
        if (totalWeight(this.entries) <= 0) throw new IllegalArgumentException("Al menos un bioma debe tener peso mayor que 0");
    }

    private static int totalWeight(List<Entry> entries) {
        return entries.stream().mapToInt(Entry::weight).sum();
    }

    public List<Entry> entries() {
        return entries;
    }

    /** Biomas de cueva: porcentaje del mapa, en centésimas, que los tiene debajo. No tienen que sumar 100. */
    public Map<Holder<Biome>, Integer> cavePercentages() {
        Map<Holder<Biome>, Integer> result = new LinkedHashMap<>();
        for (Entry cave : caves) {
            if (cave.weight() > 0) result.merge(cave.biome(), cave.weight(), Integer::sum);
        }
        return result;
    }

    /** Porcentaje de cada bioma de superficie en centésimas, sumando exactamente 100 % (10000). */
    public Map<Holder<Biome>, Integer> percentages() {
        Map<Holder<Biome>, Integer> result = new LinkedHashMap<>();
        for (Entry entry : entries) {
            if (entry.weight() > 0) result.merge(entry.biome(), entry.weight(), Integer::sum);
        }
        int[] percentages = BiomePercentages.normalize(result.values().stream().mapToInt(Integer::intValue).toArray());
        int i = 0;
        for (Map.Entry<Holder<Biome>, Integer> entry : result.entrySet()) entry.setValue(percentages[i++]);
        return result;
    }

    public int cellSize() {
        return cellSize;
    }

    public boolean islands() {
        return islands;
    }

    /** Relieve cuya superficie de tierra coincide con el porcentaje de biomas terrestres. */
    public IslandTerrain islandTerrain() {
        return groups.get().terrain();
    }

    // En un mundo de islas los biomas se reparten por separado en el mar, la costa y el interior.
    private record Groups(List<Entry> sea, List<Entry> beach, List<Entry> inland, IslandTerrain terrain, float beachEnd) {}

    // Se calcula al usarse y no al crear el objeto: antes las etiquetas de los biomas aún no están cargadas.
    private Groups createGroups() {
        List<Entry> sea = entries.stream().filter(e -> e.biome().is(BiomeTags.IS_OCEAN)).toList();
        List<Entry> beach = entries.stream().filter(e -> e.biome().is(BiomeTags.IS_BEACH)).toList();
        List<Entry> inland = entries.stream().filter(e -> !sea.contains(e) && !beach.contains(e)).toList();
        double total = totalWeight(entries);
        double inlandFraction = totalWeight(inland) / total;
        IslandTerrain terrain = new IslandTerrain(inlandFraction + totalWeight(beach) / total);
        return new Groups(sea, beach, inland, terrain, terrain.beachEnd(inlandFraction));
    }

    // Biomas posibles en un punto: todos, salvo en un mundo de islas.
    private List<Entry> candidates(Climate.Sampler sampler, int qx, int qz) {
        if (!islands) return entries;
        Groups g = groups.get();
        float continentalness = sampler.continentalness().sampleValue(QuartPos.toBlock(qx), 0, QuartPos.toBlock(qz));
        List<Entry> group = IslandTerrain.isSea(continentalness) ? g.sea() : continentalness < g.beachEnd() ? g.beach() : g.inland();
        return totalWeight(group) > 0 ? group : entries;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.concat(
                Stream.concat(entries.stream(), caves.stream()).filter(e -> e.weight() > 0).map(Entry::biome),
                centerBiome.stream());
    }

    @Override
    public NoiseBiomeResolver createResolver(Climate.Sampler sampler) {
        long seed = seedFor(sampler);
        // Lo costoso no depende de la altura: se recuerda cada columna del chunk para no recalcularla.
        // Column es inmutable, así que es seguro aunque varios hilos compartan el resolver.
        Column[] columns = new Column[16];
        return (x, y, z) -> {
            int index = (x & 3) << 2 | (z & 3);
            Column column = columns[index];
            if (column == null || column.x() != x || column.z() != z) {
                column = new Column(x, z,
                        isCenter(x, z) ? centerBiome.get() : pick(seed, x, z, candidates(sampler, x, z)),
                        caves.isEmpty() ? null : pickCave(seed, x, z));
                columns[index] = column;
            }
            return column.cave() != null && isUnderground(sampler, x, y, z) ? column.cave() : column.biome();
        };
    }

    // ---------- lógica ----------

    // Mismo círculo de 64 chunks que usa el End del juego.
    private boolean isCenter(int qx, int qz) {
        long chunkX = qx >> 2, chunkZ = qz >> 2;
        return centerBiome.isPresent() && chunkX * chunkX + chunkZ * chunkZ <= 4096L;
    }

    // El juego no da la semilla del mundo aquí, así que se deduce del ruido del clima en puntos fijos.
    private long seedFor(Climate.Sampler sampler) {
        CachedSeed c = cached;
        DensitySampler temperature = sampler.temperature().sampler();
        DensitySampler erosion = sampler.erosion().sampler();
        if (c != null && c.temperature() == temperature && c.erosion() == erosion) return c.seed();
        long h = 0x9E3779B97F4A7C15L;
        // El End solo tiene la forma de las islas, con muchos valores repetidos: necesita más puntos.
        int samples = centerBiome.isPresent() ? 64 : 4;
        for (int i = 1; i <= samples; i++) {
            Climate.TargetPoint p = sampler.sample(i * 1013, 0, i * 877);
            h = mix(h ^ p.temperature());
            h = mix(h ^ p.humidity());
            h = mix(h ^ p.continentalness());
            h = mix(h ^ p.erosion());
            h = mix(h ^ p.weirdness());
        }
        cached = new CachedSeed(temperature, erosion, h);
        return h;
    }

    private static boolean isUnderground(Climate.Sampler sampler, int qx, int qy, int qz) {
        return sampler.depth().sampleValue(QuartPos.toBlock(qx), QuartPos.toBlock(qy), QuartPos.toBlock(qz)) >= CAVE_DEPTH;
    }

    // Las cuevas usan otro reparto de celdas, para que no coincidan con los biomas de la superficie.
    private @Nullable Holder<Biome> pickCave(long seed, int qx, int qz) {
        return pick(mix(seed ^ 0xCA7EL), qx, qz, caves, Math.max(BiomePercentages.TOTAL, totalWeight(caves)));
    }

    private Holder<Biome> pick(long seed, int qx, int qz, List<Entry> candidates) {
        return pick(seed, qx, qz, candidates, totalWeight(candidates));
    }

    // Celdas con punto aleatorio (Voronoi): cada celda elige su bioma según los pesos.
    // Antes de buscar la celda se desplaza la posición con ruido, para que las fronteras no sean rectas.
    // Devuelve null en la parte de "total" que los candidatos no cubren.
    private @Nullable Holder<Biome> pick(long seed, int qx, int qz, List<Entry> candidates, int total) {
        int s = cellQuarts;
        double x = qx + warp(seed, qx, qz, 2);
        double z = qz + warp(seed, qx, qz, 3);
        int cx = (int) Math.floor(x / s);
        int cz = (int) Math.floor(z / s);
        double best = Double.MAX_VALUE;
        int bestX = cx, bestZ = cz;
        // El punto más cercano puede estar a dos celdas de distancia.
        for (int nz = cz - 2; nz <= cz + 2; nz++) {
            for (int nx = cx - 2; nx <= cx + 2; nx++) {
                long h = hash(seed, nx, nz, 0);
                double px = (nx + unit(h)) * s;
                double pz = (nz + unit(mix(h))) * s;
                double d = (x - px) * (x - px) + (z - pz) * (z - pz);
                if (d < best) { best = d; bestX = nx; bestZ = nz; }
            }
        }
        double r = unit(hash(seed, bestX, bestZ, 1)) * total;
        for (Entry e : candidates) {
            r -= e.weight();
            if (r < 0) return e.biome();
        }
        return null;
    }

    private double warp(long seed, int qx, int qz, int salt) {
        return cellQuarts * WARP_STRENGTH
                * SmoothNoise.layered(seed, qx, qz, cellQuarts, WARP_SMALLEST_DETAIL, WARP_ROUGHNESS, salt);
    }
}
