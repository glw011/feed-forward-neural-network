package io.github.glw011.ffnn.cli.legacy;

import java.util.Arrays;
import java.util.List;

import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

/** A network's name, sizes and training settings, before it is built. */
public final class NeuralNetwork {
    private final String name;
    private int inputSize;
    private int outputSize;
    private final List<Integer> hiddenSizes;
    private final TrainingSettings settings;

    public NeuralNetwork(String name, NetworkConfig config) {
        this.name = name;
        this.inputSize = config.inputSize();
        this.outputSize = config.outputSize();
        this.hiddenSizes = Arrays.stream(config.hiddenSizes()).boxed().toList();
        this.settings = new TrainingSettings(config.epochs(), config.batchSize(), config.learningRate());
    }

    /** A container holding the default MNIST network (784 inputs, one hidden layer of 64, 10 outputs). */
    public static NetworkContainer defaultMnistNetwork() {
        NetworkContainer c = new NetworkContainer();
        TrainingSettings t = SettingsLimits.DEFAULT_TRAINING;
        c.setNetwork(new NeuralNetwork("Default MNIST", new NetworkConfig(784, 10,
                new int[] {SettingsLimits.DEFAULT_NEURONS}, t.batchSize(), t.epochs(), t.learningRate())));
        return c;
    }

    public String name() { return name; }
    public int inputSize() { return inputSize; }
    public int outputSize() { return outputSize; }
    public TrainingSettings settings() { return settings; }

    public void adjustInputSize(int size) { inputSize = size; }
    public void adjustOutputSize(int size) { outputSize = size; }

    public NetworkStructure structure() {
        return NetworkStructure.of(inputSize, hiddenSizes, outputSize);
    }
}
