package io.github.glw011.ffnn.engine.train;

import java.util.Objects;

import io.github.glw011.ffnn.engine.model.Prediction;

/** {@link Samples} backed by {@code double[][]} inputs and one-hot targets. */
final class ArraySamples implements Samples {
    private final double[][] inputs;
    private final int[] labels;
    private final int classCount;

    ArraySamples(double[][] inputs, double[][] targets) {
        Objects.requireNonNull(inputs, "inputs");
        Objects.requireNonNull(targets, "targets");
        if (inputs.length != targets.length) {
            throw new IllegalArgumentException(inputs.length + " inputs but " + targets.length + " targets");
        }
        if (inputs.length == 0) throw new IllegalArgumentException("At least one sample is required");
        this.inputs = inputs;
        this.classCount = targets[0].length;
        this.labels = new int[targets.length];
        for (int i = 0; i < targets.length; i++) labels[i] = Prediction.argmax(targets[i]);
    }

    @Override public int size() { return inputs.length; }
    @Override public int inputSize() { return inputs[0].length; }
    @Override public int classCount() { return classCount; }
    @Override public int label(int i) { return labels[i]; }

    @Override
    public void copyInput(int i, double[] dest) {
        System.arraycopy(inputs[i], 0, dest, 0, dest.length);
    }
}
