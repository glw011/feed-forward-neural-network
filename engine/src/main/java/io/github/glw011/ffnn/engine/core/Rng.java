package io.github.glw011.ffnn.engine.core;

import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

/**
 * Creates seeded random generators. All engine randomness goes through here so that a seed fully
 * determines a training run (same seed, data, and settings give bit-identical results).
 */
public final class Rng {
    private Rng() {}

    /** A deterministic generator for {@code seed}. The algorithm is fixed, so results match across JVMs. */
    public static RandomGenerator create(long seed) {
        return new SplittableRandom(seed);
    }
}
