package io.github.glw011.ffnn.engine.train;

import java.util.Objects;

/**
 * Labelled examples in the form the engine works with.
 *
 * @param inputs  {@code [sample][input]}
 * @param targets {@code [sample][class]}, one-hot
 */
public record Samples(double[][] inputs, double[][] targets) {

    public Samples {
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(targets, "targets");
        if (inputs.length != targets.length) {
            throw new IllegalArgumentException(inputs.length + " inputs but " + targets.length + " targets");
        }
        if (inputs.length == 0) throw new IllegalArgumentException("At least one sample is required");
    }

    public int size() {
        return inputs.length;
    }
}
