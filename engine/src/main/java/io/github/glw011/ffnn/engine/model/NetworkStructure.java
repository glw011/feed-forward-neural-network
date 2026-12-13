package io.github.glw011.ffnn.engine.model;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import io.github.glw011.ffnn.engine.activation.Activations;
import io.github.glw011.ffnn.engine.activation.Relu;
import io.github.glw011.ffnn.engine.activation.Softmax;
import io.github.glw011.ffnn.engine.init.HeNormal;
import io.github.glw011.ffnn.engine.init.Initializers;
import io.github.glw011.ffnn.engine.init.XavierNormal;
import io.github.glw011.ffnn.engine.loss.CrossEntropy;
import io.github.glw011.ffnn.engine.loss.Losses;

/**
 * The shape of a fully-connected network and the ids of the components it uses. Immutable.
 *
 * @param inputSize          number of inputs (e.g. 784 pixels)
 * @param hiddenSizes        neurons in each hidden layer, first to last (may be empty)
 * @param outputSize         number of outputs/classes (e.g. 10 digits)
 * @param hiddenActivation   activation id for hidden layers
 * @param outputActivation   activation id for the output layer
 * @param loss               loss id
 * @param hiddenInitializer  weight initializer id for hidden layers
 * @param outputInitializer  weight initializer id for the output layer
 */
public record NetworkStructure(
        int inputSize,
        List<Integer> hiddenSizes,
        int outputSize,
        String hiddenActivation,
        String outputActivation,
        String loss,
        String hiddenInitializer,
        String outputInitializer) {

    public static final int MAX_HIDDEN_LAYERS = 20;
    public static final int MAX_LAYER_SIZE = 1024;

    public NetworkStructure {
        hiddenSizes = List.copyOf(Objects.requireNonNull(hiddenSizes, "hiddenSizes"));
        if (inputSize < 1) throw new IllegalArgumentException("Input size must be at least 1, but was " + inputSize);
        if (outputSize < 2) throw new IllegalArgumentException("Output size must be at least 2, but was " + outputSize);
        if (hiddenSizes.size() > MAX_HIDDEN_LAYERS) {
            throw new IllegalArgumentException("A network can have at most " + MAX_HIDDEN_LAYERS
                    + " hidden layers, but " + hiddenSizes.size() + " were requested");
        }
        for (int i = 0; i < hiddenSizes.size(); i++) {
            int size = hiddenSizes.get(i);
            if (size < 1 || size > MAX_LAYER_SIZE) {
                throw new IllegalArgumentException("Hidden layer " + (i + 1) + " must have 1-" + MAX_LAYER_SIZE
                        + " neurons, but had " + size);
            }
        }
        requireKnown(Activations.REGISTRY.contains(hiddenActivation), "activation", hiddenActivation);
        requireKnown(Activations.REGISTRY.contains(outputActivation), "activation", outputActivation);
        requireKnown(Losses.REGISTRY.contains(loss), "loss", loss);
        requireKnown(Initializers.REGISTRY.contains(hiddenInitializer), "initializer", hiddenInitializer);
        requireKnown(Initializers.REGISTRY.contains(outputInitializer), "initializer", outputInitializer);
    }

    /** A structure with the standard components: ReLU + He for hidden layers, softmax + Xavier + cross-entropy for output. */
    public static NetworkStructure of(int inputSize, List<Integer> hiddenSizes, int outputSize) {
        return new NetworkStructure(inputSize, hiddenSizes, outputSize,
                Relu.ID, Softmax.ID, CrossEntropy.ID, HeNormal.ID, XavierNormal.ID);
    }

    /** Convenience for {@link #of(int, List, int)}. */
    public static NetworkStructure of(int inputSize, int[] hiddenSizes, int outputSize) {
        return of(inputSize, java.util.Arrays.stream(hiddenSizes).boxed().toList(), outputSize);
    }

    public int hiddenLayerCount() {
        return hiddenSizes.size();
    }

    /** Number of weight layers (hidden layers + the output layer). */
    public int layerCount() {
        return hiddenSizes.size() + 1;
    }

    /** Neurons in weight layer {@code i} (0 = first hidden layer, or the output layer if there are none). */
    public int layerSize(int i) {
        return i < hiddenSizes.size() ? hiddenSizes.get(i) : outputSize;
    }

    /** Inputs to weight layer {@code i}. */
    public int layerInputSize(int i) {
        return i == 0 ? inputSize : hiddenSizes.get(i - 1);
    }

    /** Total number of weights plus biases. */
    public long parameterCount() {
        long total = 0;
        for (int i = 0; i < layerCount(); i++) total += (long) layerSize(i) * (layerInputSize(i) + 1);
        return total;
    }

    /** Compact description such as {@code 784-64-64-10}. */
    public String describe() {
        String hidden = hiddenSizes.stream().map(String::valueOf).collect(Collectors.joining("-"));
        return inputSize + "-" + (hidden.isEmpty() ? "" : hidden + "-") + outputSize;
    }

    private static void requireKnown(boolean known, String kind, String id) {
        if (!known) throw new IllegalArgumentException("Unknown " + kind + " '" + id + "'");
    }
}
