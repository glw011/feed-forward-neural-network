package io.github.glw011.ffnn.engine.train;

/**
 * Labelled examples for training or testing. An interface rather than arrays so large datasets can
 * keep compact storage (e.g. MNIST pixels as bytes) and hand the engine one normalized sample at a time.
 */
public interface Samples {

    int size();

    int inputSize();

    int classCount();

    /** Writes sample {@code i}'s inputs into {@code dest} (length {@link #inputSize()}). */
    void copyInput(int i, double[] dest);

    /** Sample {@code i}'s class, {@code 0 <= label < classCount()}. */
    int label(int i);

    /**
     * Samples backed by plain arrays.
     *
     * @param inputs  {@code [sample][input]}
     * @param targets {@code [sample][class]}, one-hot
     */
    static Samples of(double[][] inputs, double[][] targets) {
        return new ArraySamples(inputs, targets);
    }
}
