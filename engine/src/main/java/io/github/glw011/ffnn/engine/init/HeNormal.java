package io.github.glw011.ffnn.engine.init;

import java.util.random.RandomGenerator;

/** He (Kaiming) normal initialization, {@code N(0, 2 / fanIn)}: the standard choice for ReLU layers. */
public final class HeNormal implements Initializer {
    public static final String ID = "he_normal";
    public static final HeNormal INSTANCE = new HeNormal();

    private HeNormal() {}

    @Override public String id() { return ID; }

    @Override
    public void initialize(double[][] weights, int fanIn, int fanOut, RandomGenerator rng) {
        double std = Math.sqrt(2.0 / fanIn);
        for (double[] row : weights) {
            for (int j = 0; j < row.length; j++) row[j] = rng.nextGaussian() * std;
        }
    }
}
