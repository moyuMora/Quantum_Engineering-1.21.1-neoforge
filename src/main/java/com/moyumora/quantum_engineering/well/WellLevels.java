package com.moyumora.quantum_engineering.well;

import com.moyumora.quantum_engineering.network.Fraction;

import java.math.BigDecimal;
import java.math.MathContext;

/** Sorted capacities or occupied levels. A zero marks an absent dimension. */
public record WellLevels(int x, int y, int z) {
    public static final int MAX = 10;
    public static final WellLevels NONE = new WellLevels(0, 0, 0);

    public static WellLevels sorted(int a, int b, int c) {
        int high = Math.max(a, Math.max(b, c)), low = Math.min(a, Math.min(b, c));
        return new WellLevels(high, a + b + c - high - low, low);
    }

    public int dimensions() { return z > 0 ? 3 : y > 0 ? 2 : x > 0 ? 1 : 0; }

    public static double maxEnergy(Fraction probability) {
        // Large exact denominators can overflow a double before the division.
        double p = new BigDecimal(probability.numerator())
                .divide(new BigDecimal(probability.denominator()), MathContext.DECIMAL64).doubleValue();
        if (p == 0) return 1000;
        double entropy = -(p * Math.log(p) + (1 - p) * Math.log1p(-p)) / Math.log(2);
        return Math.round((1 - entropy) * 100000) / 100.0;
    }

    public WellLevels forType(WellType type) {
        return type.maxDimensions() == 1 ? new WellLevels(x, 0, 0) : this;
    }

    public WellLevels fit(WellType type, double energy) {
        int d = Math.min(type.maxDimensions(), dimensions());
        if (d == 0) return NONE;
        int n = Math.min(type.maxLevel(), d == 3 ? z : d == 2 ? y : x);
        while (n > 0 && type.energy(n) * d > energy) n--;
        return new WellLevels(n, d >= 2 ? n : 0, d == 3 ? n : 0);
    }
}
