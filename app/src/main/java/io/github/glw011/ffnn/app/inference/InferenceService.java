package io.github.glw011.ffnn.app.inference;

import java.util.Objects;

import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.Prediction;

/** Asks a network what a drawing is (FR-80, FR-81). Use on one thread; it keeps its own copy of the weights. */
public final class InferenceService {
    /**
     * @param input      the 28×28 picture the network sees
     * @param prediction its guess, or null when nothing is drawn yet
     */
    public record Guess(double[] input, Prediction prediction) {
        public boolean empty() { return prediction == null; }
    }

    private final Network network;

    /** Copies {@code network}, so training elsewhere can't change it halfway through a guess. */
    public InferenceService(Network network) {
        this.network = Objects.requireNonNull(network).copy();
        if (network.structure().inputSize() != MnistPreprocessor.SIZE * MnistPreprocessor.SIZE) {
            throw new IllegalArgumentException("Drawing needs a network with 28 × 28 = 784 inputs");
        }
    }

    public Guess guess(double[] ink, int width, int height) {
        double[] input = MnistPreprocessor.process(ink, width, height);
        boolean blank = true;
        for (double v : input) if (v > 0) { blank = false; break; }
        return new Guess(input, blank ? null : network.predict(input));
    }
}
