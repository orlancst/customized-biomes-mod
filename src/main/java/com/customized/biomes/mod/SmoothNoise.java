package com.customized.biomes.mod;

/** Ruido suave y números pseudoaleatorios que dependen solo de la semilla y la posición. */
final class SmoothNoise {
	private SmoothNoise() {
	}

	static long mix(long z) {
		z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
		return z ^ (z >>> 31);
	}

	static long hash(long seed, int x, int z, int salt) {
		return mix(seed ^ mix(x * 0x9E3779B97F4A7C15L + mix(z + salt * 0xC2B2AE3D27D4EB4FL)));
	}

	/** Convierte un hash en un número entre 0 y 1. */
	static double unit(long h) {
		return (h >>> 11) * 0x1.0p-53;
	}

	/**
	 * Suma de capas de ruido: la primera hace formas de tamaño "size" y cada una añade detalle
	 * a la mitad de escala, con un peso "roughness" respecto a la anterior.
	 */
	static double layered(long seed, double x, double z, double size, double smallestSize, double roughness, int salt) {
		double sum = 0;
		double amplitude = 1;
		for (int layer = 0; size >= smallestSize; layer++, size /= 2, amplitude *= roughness) {
			sum += amplitude * noise(seed, x / size, z / size, salt + 2 * layer);
		}
		return sum;
	}

	// Ruido de gradiente (tipo Perlin), entre -1 y 1 aproximadamente.
	private static double noise(long seed, double x, double z, int salt) {
		int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
		double fx = x - ix, fz = z - iz;
		double u = fx * fx * fx * (fx * (fx * 6 - 15) + 10);
		double v = fz * fz * fz * (fz * (fz * 6 - 15) + 10);
		double near = lerp(u, gradient(seed, ix, iz, salt, fx, fz), gradient(seed, ix + 1, iz, salt, fx - 1, fz));
		double far = lerp(u, gradient(seed, ix, iz + 1, salt, fx, fz - 1), gradient(seed, ix + 1, iz + 1, salt, fx - 1, fz - 1));
		return lerp(v, near, far);
	}

	private static double gradient(long seed, int ix, int iz, int salt, double dx, double dz) {
		double angle = unit(hash(seed, ix, iz, salt)) * 2 * Math.PI;
		return Math.cos(angle) * dx + Math.sin(angle) * dz;
	}

	private static double lerp(double t, double a, double b) {
		return a + t * (b - a);
	}
}
