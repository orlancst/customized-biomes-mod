package com.customized.biomes.mod;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Interval;
import net.minecraft.world.level.levelgen.densityfunction.DensityBuffer;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunction;
import net.minecraft.world.level.levelgen.densityfunction.DensityFunctions;
import net.minecraft.world.level.levelgen.densityfunction.DensitySampler;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.densityfunction.DfRewriteRule;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Relieve del "mundo de islas". El juego decide dónde hay mar y dónde tierra con una función llamada
 * "continentalidad" (negativa = mar, positiva = interior). Esta clase la sustituye por otra que crea
 * islas pequeñas y cuya superficie de tierra es exactamente la pedida.
 */
public record IslandTerrain(double landFraction) implements DensityFunction {
	private static final ResourceKey<DensityFunction> CONTINENTS =
			ResourceKey.create(Registries.DENSITY_FUNCTION, Identifier.withDefaultNamespace("overworld/continents"));
	private static final Identifier SEED = CustomizedBiomesMod.id("islands");

	private static final double ISLAND_SIZE = 400;   // en bloques: escala de las islas y de la distancia entre ellas
	private static final double SMALLEST_DETAIL = 24;
	private static final double ROUGHNESS = 0.45;
	private static final double COAST = -0.14;       // continentalidad a la que el terreno del juego sale del agua
	private static final double STEEPNESS = 2.0;     // cuánto sube la tierra (y baja el fondo) al alejarse de la costa
	private static final float DEEPEST = -1.0F;
	private static final float HIGHEST = 1.0F;

	// Valores del ruido ordenados, para saber qué altura deja por encima un porcentaje dado del mapa.
	private static final double[] SORTED_NOISE = new double[1 << 16];

	static {
		for (int i = 0; i < SORTED_NOISE.length; i++) SORTED_NOISE[i] = noise(SmoothNoise.mix(i + 1), i * 37.7, i * 91.3);
		Arrays.sort(SORTED_NOISE);
	}

	private static double noise(long seed, double x, double z) {
		return SmoothNoise.layered(seed, x, z, ISLAND_SIZE, SMALLEST_DETAIL, ROUGHNESS, 0);
	}

	/** Valor del ruido que solo supera la fracción indicada del mapa. */
	private static double levelFor(double fractionAbove) {
		if (fractionAbove <= 0) return SORTED_NOISE[SORTED_NOISE.length - 1] + 1;
		if (fractionAbove >= 1) return SORTED_NOISE[0] - 0.01;
		return SORTED_NOISE[(int) ((1 - fractionAbove) * (SORTED_NOISE.length - 1))];
	}

	private static float continentalness(double noise, double coastLevel) {
		return (float) Math.clamp(COAST + (noise - coastLevel) * STEEPNESS, DEEPEST, HIGHEST);
	}

	static boolean isSea(float continentalness) {
		return continentalness < (float) COAST;
	}

	/** Continentalidad a partir de la cual queda tierra adentro la fracción indicada del mapa; por debajo es playa. */
	float beachEnd(double inlandFraction) {
		if (inlandFraction >= landFraction) return (float) COAST;
		return continentalness(levelFor(inlandFraction), levelFor(landFraction));
	}

	/**
	 * Sustituye la continentalidad dentro de una fórmula del terreno, incluidas las fórmulas a las que hace referencia.
	 * "continents" es la original: el buscador del punto de aparición la pide directamente, sin referencia.
	 */
	public DensityFunction applyTo(DensityFunction function, DensityFunction continents) {
		if (function == continents || continents instanceof DensityFunctions.HolderHolder reference && function == reference.function().value()) {
			return this;
		}
		return new Replacer().rewrite(function);
	}

	private class Replacer implements DfRewriteRule {
		private final Map<Holder<DensityFunction>, DensityFunction> done = new HashMap<>();
		private boolean replaced;

		@Override
		public DensityFunction rewrite(DensityFunction function) {
			if (!(function instanceof DensityFunctions.HolderHolder reference)) return function.rewriteChildren(this);
			if (reference.function().is(CONTINENTS)) {
				replaced = true;
				return IslandTerrain.this;
			}
			DensityFunction result = done.get(reference.function());
			if (result == null) {
				// Las referencias sin continentalidad se dejan como están: es mucho más rápido.
				boolean before = replaced;
				replaced = false;
				DensityFunction rewritten = rewrite(reference.function().value());
				result = replaced ? rewritten : function;
				replaced |= before;
				done.put(reference.function(), result);
			} else if (result != function) {
				replaced = true;
			}
			return result;
		}
	}

	@Override
	public DensitySampler compileSampler(CompileContext context) {
		return new Sampler(context.createRandom(SEED).nextLong(), levelFor(landFraction));
	}

	@Override
	public DensityFunction rewriteChildren(DfRewriteRule rule) {
		return this;
	}

	@Override
	public Interval range() {
		return Interval.of(DEEPEST, HIGHEST);
	}

	@Override
	public int domainAxes() {
		return AXIS_X | AXIS_Z;
	}

	@Override
	public MapCodec<? extends DensityFunction> codec() {
		throw new UnsupportedOperationException("Se recalcula al cargar el mundo; no se guarda");
	}

	@Override
	public String getDebugName() {
		return SEED.toString();
	}

	private record Sampler(long seed, double coastLevel) implements DensitySampler {
		@Override
		public float sampleValue(SamplerContext context, int x, int y, int z) {
			return continentalness(noise(seed, x, z), coastLevel);
		}

		@Override
		public void sampleVolume(SamplerContext context, DensityBuffer output, DensityVolume volume) {
			for (int x = 0; x < volume.sizeX(); x++) {
				for (int z = 0; z < volume.sizeZ(); z++) {
					output.setRange(volume.indexUnchecked(x, 0, z), volume.sizeY(),
							sampleValue(context, volume.blockX(x), 0, volume.blockZ(z)));
				}
			}
		}
	}
}
