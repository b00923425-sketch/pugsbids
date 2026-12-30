package com.pugoffical.pugauction;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Locale;

/** Reads and writes money the way players type it: 500k, 2.5m, 1b, 1,000. */
public final class Money {
	private Money() {
	}

	/** Returns -1 if the text isn't an amount. */
	public static long parse(String text) {
		if (text == null) return -1;
		String s = text.trim().toLowerCase(Locale.ROOT).replace("$", "").replace(",", "");
		if (s.isEmpty() || s.length() > 20) return -1;

		long scale = switch (s.charAt(s.length() - 1)) {
			case 'k' -> 1_000L;
			case 'm' -> 1_000_000L;
			case 'b' -> 1_000_000_000L;
			case 't' -> 1_000_000_000_000L;
			default -> 1L;
		};
		if (scale > 1) s = s.substring(0, s.length() - 1);
		if (!s.matches("\\d+(\\.\\d*)?|\\.\\d+")) return -1;

		BigDecimal value = new BigDecimal(s).multiply(BigDecimal.valueOf(scale));
		if (value.compareTo(BigDecimal.valueOf(1_000_000_000_000_000L)) > 0) return -1;
		return value.setScale(0, RoundingMode.DOWN).longValue();
	}

	public static String format(long amount) {
		long[] scales = {1_000_000_000_000L, 1_000_000_000L, 1_000_000L, 1_000L};
		String[] names = {"T", "B", "M", "K"};
		for (int i = 0; i < scales.length; i++) {
			if (amount >= scales[i]) {
				BigDecimal value = BigDecimal.valueOf(amount).divide(BigDecimal.valueOf(scales[i]), 2, RoundingMode.DOWN);
				return "$" + value.stripTrailingZeros().toPlainString() + names[i];
			}
		}
		return "$" + amount;
	}
}
