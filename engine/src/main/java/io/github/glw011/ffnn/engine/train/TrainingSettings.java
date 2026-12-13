package io.github.glw011.ffnn.engine.train;

/**
 * How to train. The app layer applies the stricter, user-facing limits (e.g. epochs 1-100); the
 * engine only rejects values that make no sense.
 *
 * @param epochs       full passes through the training samples
 * @param batchSize    samples per weight update
 * @param learningRate step size for each update
 */
public record TrainingSettings(int epochs, int batchSize, double learningRate) {

    public TrainingSettings {
        if (epochs < 1) throw new IllegalArgumentException("Epochs must be at least 1, but was " + epochs);
        if (batchSize < 1) throw new IllegalArgumentException("Batch size must be at least 1, but was " + batchSize);
        if (!(learningRate > 0) || !Double.isFinite(learningRate)) {
            throw new IllegalArgumentException("Learning rate must be a positive number, but was " + learningRate);
        }
    }
}
