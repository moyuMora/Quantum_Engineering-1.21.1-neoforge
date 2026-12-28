package com.moyumora.quantum_engineering.well;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

public enum WellType {
    SQUARE("square_well", WellLevels.MAX, 3),
    HARMONIC("harmonic_well", 25, 3),
    ATOMIC("atomic_well", 100, 1);

    public final String id;
    private final int maxLevel;
    private final int maxDimensions;

    WellType(String id, int maxLevel, int maxDimensions) {
        this.id = id;
        this.maxLevel = maxLevel;
        this.maxDimensions = maxDimensions;
    }

    public int maxLevel() { return maxLevel; }
    public int maxDimensions() { return maxDimensions; }

    public double energy(int n) {
        if (n == 0) return 0; // Absent axis.
        return switch (this) {
            case SQUARE -> 10 * n * n;
            case HARMONIC -> (n + 0.5) * 40;
            case ATOMIC -> 1000.0 * (n - 1) / n;
        };
    }

    public double energy(WellLevels levels) {
        return energy(levels.x()) + energy(levels.y()) + energy(levels.z());
    }

    public boolean valid(WellLevels levels) {
        return levels.x() >= 1 && levels.x() <= maxLevel && levels.y() >= 0 && levels.y() <= maxLevel
                && levels.z() >= 0 && levels.z() <= maxLevel && (levels.z() == 0 || levels.y() > 0)
                && levels.dimensions() <= maxDimensions;
    }

    public Codec<WellLevels> codec() {
        return RecordCodecBuilder.<WellLevels>create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(WellLevels::x),
                Codec.INT.optionalFieldOf("y", 0).forGetter(WellLevels::y),
                Codec.INT.optionalFieldOf("z", 0).forGetter(WellLevels::z)
        ).apply(i, WellLevels::new)).validate(levels -> valid(levels) ? DataResult.success(levels)
                : DataResult.error(() -> "Invalid " + id + " levels: " + levels));
    }
}
