package io.github.glw011.ffnn.engine.train;

import java.util.Arrays;

import io.github.glw011.ffnn.engine.model.NetworkStructure;

/** Accumulated loss gradients for every weight and bias of a network. */
public final class Gradients {
    final double[][][] weights;   // [layer][neuron][input]
    final double[][] biases;      // [layer][neuron]

    public Gradients(NetworkStructure structure) {
        int layers = structure.layerCount();
        weights = new double[layers][][];
        biases = new double[layers][];
        for (int l = 0; l < layers; l++) {
            weights[l] = new double[structure.layerSize(l)][structure.layerInputSize(l)];
            biases[l] = new double[structure.layerSize(l)];
        }
    }

    public double[][] weights(int layer) { return weights[layer]; }
    public double[] biases(int layer) { return biases[layer]; }

    /** Multiplies every gradient by {@code factor} (used to average over a batch). */
    public void scale(double factor) {
        for (int l = 0; l < weights.length; l++) {
            for (double[] row : weights[l]) for (int j = 0; j < row.length; j++) row[j] *= factor;
            for (int i = 0; i < biases[l].length; i++) biases[l][i] *= factor;
        }
    }

    public void clear() {
        for (int l = 0; l < weights.length; l++) {
            for (double[] row : weights[l]) Arrays.fill(row, 0.0);
            Arrays.fill(biases[l], 0.0);
        }
    }
}
