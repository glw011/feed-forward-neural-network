package io.github.glw011.ffnn.engine.init;

import java.util.random.RandomGenerator;

/** Xavier (Glorot) normal initialization, {@code N(0, 2 / (fanIn + fanOut))}: used for the softmax output layer. */
public final class XavierNormal implements Initializer {
    public static final String ID = "xavier_normal";
    public static final XavierNormal INSTANCE = new XavierNormal();

    private XavierNormal() {}

    @Override public String id() { return ID; }

    @Override
    public void initialize(double[][] weights, int fanIn, int fanOut, RandomGenerator rng) {
        double std = Math.sqrt(2.0 / (fanIn + fanOut));
        for (double[] row : weights) {
            for (int j = 0; j < row.length; j++) row[j] = rng.nextGaussian() * std;
        }
    }
}
