package com.customized.biomes.mod;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Comparator;
import java.util.OptionalInt;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Cálculos con porcentajes. Se guardan como enteros en centésimas (100 % = 10000)
 * para que la suma sea exacta: con decimales de Java, 0.1 + 0.2 no da 0.3.
 */
public final class BiomePercentages {
	public static final int TOTAL = 10000;

	private static final Pattern NUMBER = Pattern.compile("\\d{1,3}([.,]\\d{0,2})?");

	private BiomePercentages() {
	}

	/** Convierte "12.5" o "12,5" en 1250. Vacío si no es un porcentaje entre 0 y 100. */
	public static OptionalInt parse(String text) {
		String trimmed = text.trim();
		if (!NUMBER.matcher(trimmed).matches()) return OptionalInt.empty();
		int value = new BigDecimal(trimmed.replace(',', '.')).movePointRight(2).intValueExact();
		return value <= TOTAL ? OptionalInt.of(value) : OptionalInt.empty();
	}

	/** Convierte 1250 en "12.5". */
	public static String format(int hundredths) {
		return BigDecimal.valueOf(hundredths, 2).stripTrailingZeros().toPlainString();
	}

	/** Reparte el 100 % en partes iguales; las centésimas sobrantes van a los primeros. */
	public static int[] equalSplit(int count) {
		int[] weights = new int[count];
		Arrays.fill(weights, 1);
		return normalize(weights);
	}

	/** Reparte amount (en centésimas) en count partes iguales; las sobrantes van a las primeras. */
	public static int[] split(int amount, int count) {
		int[] parts = new int[count];
		if (count == 0) return parts;
		Arrays.fill(parts, Math.max(0, amount) / count);
		for (int i = 0; i < Math.max(0, amount) % count; i++) parts[i]++;
		return parts;
	}

	/** Escala unos pesos cualesquiera para que sumen exactamente 100 %, manteniendo la proporción. */
	public static int[] normalize(int[] weights) {
		long sum = IntStream.of(weights).asLongStream().sum();
		int[] result = new int[weights.length];
		if (sum <= 0) return result;

		int assigned = 0;
		for (int i = 0; i < weights.length; i++) {
			result[i] = (int) ((long) weights[i] * TOTAL / sum);
			assigned += result[i];
		}

		// Lo perdido al redondear se da a quienes más perdieron.
		int[] byRemainder = IntStream.range(0, weights.length).boxed()
				.sorted(Comparator.comparingLong(i -> -((long) weights[i] * TOTAL % sum)))
				.mapToInt(Integer::intValue)
				.toArray();
		for (int i = 0; i < TOTAL - assigned; i++) result[byRemainder[i]]++;
		return result;
	}
}
