package io.github.glw011.ffnn.engine.model;

import java.util.Objects;
import java.util.random.RandomGenerator;

import io.github.glw011.ffnn.engine.activation.Activations;
import io.github.glw011.ffnn.engine.core.Rng;
import io.github.glw011.ffnn.engine.init.Initializer;
import io.github.glw011.ffnn.engine.init.Initializers;
import io.github.glw011.ffnn.engine.loss.Loss;
import io.github.glw011.ffnn.engine.loss.Losses;

/**
 * A fully-connected feed-forward neural network: its structure plus the weights and biases of every
 * layer. Not thread-safe: use {@link #copy()} to give another thread its own network.
 */
public final class Network {
    private final NetworkStructure structure;
    private final DenseLayer[] layers;
    private final Loss loss;

    private Network(NetworkStructure structure) {
        this.structure = Objects.requireNonNull(structure);
        this.layers = new DenseLayer[structure.layerCount()];
        for (int i = 0; i < layers.length; i++) {
            boolean output = i == layers.length - 1;
            layers[i] = new DenseLayer(structure.layerInputSize(i), structure.layerSize(i),
                    Activations.get(output ? structure.outputActivation() : structure.hiddenActivation()));
        }
        this.loss = Losses.get(structure.loss());
    }

    /** Creates a network with freshly initialized weights (biases 0) from {@code seed}. */
    public static Network create(NetworkStructure structure, long seed) {
        Network network = new Network(structure);
        network.initialize(seed);
        return network;
    }

    /**
     * Creates a network from saved parameters.
     *
     * @param weights {@code [layer][neuron][input]}
     * @param biases  {@code [layer][neuron]}
     * @throws IllegalArgumentException if any array's shape doesn't match the structure
     */
    public static Network fromParameters(NetworkStructure structure, double[][][] weights, double[][] biases) {
        Network network = new Network(structure);
        if (weights.length != network.layers.length || biases.length != network.layers.length) {
            throw new IllegalArgumentException("Expected parameters for " + network.layers.length
                    + " layers, but got " + weights.length + " weight and " + biases.length + " bias layers");
        }
        for (int l = 0; l < network.layers.length; l++) {
            DenseLayer layer = network.layers[l];
            if (weights[l].length != layer.size() || biases[l].length != layer.size()) {
                throw new IllegalArgumentException("Layer " + (l + 1) + " should have " + layer.size() + " neurons");
            }
            for (int i = 0; i < layer.size(); i++) {
                if (weights[l][i].length != layer.inputSize()) {
                    throw new IllegalArgumentException("Layer " + (l + 1) + " neuron " + i + " should have "
                            + layer.inputSize() + " weights, but had " + weights[l][i].length);
                }
                System.arraycopy(weights[l][i], 0, layer.weights()[i], 0, layer.inputSize());
            }
            System.arraycopy(biases[l], 0, layer.biases(), 0, layer.size());
        }
        return network;
    }

    /** Re-initializes every weight from {@code seed} using the structure's initializers, and zeroes biases. */
    public void initialize(long seed) {
        RandomGenerator rng = Rng.create(seed);
        for (int l = 0; l < layers.length; l++) {
            boolean output = l == layers.length - 1;
            Initializer init = Initializers.get(output ? structure.outputInitializer() : structure.hiddenInitializer());
            DenseLayer layer = layers[l];
            init.initialize(layer.weights(), layer.inputSize(), layer.size(), rng);
            java.util.Arrays.fill(layer.biases(), 0.0);
        }
    }

    /**
     * Runs the network and returns the output layer's activations. The returned array is an internal
     * buffer overwritten by the next call; use {@link #predict} for a result that is safe to keep.
     */
    public double[] forward(double[] input) {
        if (input.length != structure.inputSize()) {
            throw new IllegalArgumentException("Expected " + structure.inputSize() + " inputs, got " + input.length);
        }
        double[] a = input;
        for (DenseLayer layer : layers) a = layer.forward(a);
        return a;
    }

    /** Classifies {@code input}. */
    public Prediction predict(double[] input) {
        double[] out = forward(input).clone();
        return new Prediction(Prediction.argmax(out), out);
    }

    /** A deep copy with identical weights. */
    public Network copy() {
        Network copy = new Network(structure);
        copy.copyParametersFrom(this);
        return copy;
    }

    /** Overwrites this network's weights and biases with {@code other}'s (same structure required). */
    public void copyParametersFrom(Network other) {
        if (!structure.equals(other.structure)) {
            throw new IllegalArgumentException("Cannot copy parameters between different structures: "
                    + other.structure.describe() + " -> " + structure.describe());
        }
        for (int l = 0; l < layers.length; l++) layers[l].copyParametersFrom(other.layers[l]);
    }

    public NetworkStructure structure() { return structure; }
    public Loss loss() { return loss; }
    public int layerCount() { return layers.length; }

    /** Weight layer {@code i}: 0 is the first hidden layer; the last one is the output layer. */
    public DenseLayer layer(int i) { return layers[i]; }

    public DenseLayer outputLayer() { return layers[layers.length - 1]; }
}
