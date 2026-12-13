package io.github.glw011.ffnn.engine.model;

import io.github.glw011.ffnn.engine.activation.Activation;

/**
 * A fully-connected layer: {@code a = f(W x + b)}. Holds preallocated buffers for the last forward
 * pass, which the trainer reads during back-propagation. Not thread-safe.
 */
public final class DenseLayer {
    private final int inputSize;
    private final int size;
    private final double[][] weights;   // [neuron][input]
    private final double[] biases;
    private final Activation activation;

    // results of the most recent forward pass
    private final double[] preActivations;
    private final double[] activations;

    DenseLayer(int inputSize, int size, Activation activation) {
        this.inputSize = inputSize;
        this.size = size;
        this.weights = new double[size][inputSize];
        this.biases = new double[size];
        this.activation = activation;
        this.preActivations = new double[size];
        this.activations = new double[size];
    }

    /**
     * Runs the layer on {@code input} and returns its activations. The returned array is this layer's
     * internal buffer: it is overwritten by the next call.
     */
    public double[] forward(double[] input) {
        for (int i = 0; i < size; i++) {
            double[] w = weights[i];
            double sum = biases[i];
            for (int j = 0; j < inputSize; j++) sum += w[j] * input[j];
            preActivations[i] = sum;
        }
        activation.apply(preActivations, activations);
        return activations;
    }

    public int inputSize() { return inputSize; }
    public int size() { return size; }
    public Activation activation() { return activation; }

    /** Live weight matrix {@code [neuron][input]}; changes affect the layer. */
    public double[][] weights() { return weights; }

    /** Live bias vector; changes affect the layer. */
    public double[] biases() { return biases; }

    /** Pre-activations from the most recent {@link #forward} call. */
    public double[] preActivations() { return preActivations; }

    /** Activations from the most recent {@link #forward} call. */
    public double[] activations() { return activations; }

    void copyParametersFrom(DenseLayer other) {
        for (int i = 0; i < size; i++) System.arraycopy(other.weights[i], 0, weights[i], 0, inputSize);
        System.arraycopy(other.biases, 0, biases, 0, size);
    }
}
