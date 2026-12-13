package io.github.glw011.ffnn.engine.model;

/**
 * The network's answer for one input.
 *
 * @param label         index of the most likely class (the digit, for MNIST)
 * @param probabilities the network's output for every class (a copy, safe to keep)
 */
public record Prediction(int label, double[] probabilities) {

    /** Probability the network gave its chosen label. */
    public double confidence() {
        return probabilities[label];
    }

    /** Index of the largest value (first one on ties). */
    public static int argmax(double[] values) {
        int best = 0;
        for (int i = 1; i < values.length; i++) if (values[i] > values[best]) best = i;
        return best;
    }
}
