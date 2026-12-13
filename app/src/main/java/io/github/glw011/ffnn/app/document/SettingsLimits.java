package io.github.glw011.ffnn.app.document;

import java.util.ArrayList;
import java.util.List;

import io.github.glw011.ffnn.engine.train.TrainingSettings;

/** The user-facing limits and defaults for network settings (SPEC FR-20, FR-23). */
public final class SettingsLimits {
    private SettingsLimits() {}

    public static final int MIN_EPOCHS = 1, MAX_EPOCHS = 100;
    public static final int MIN_BATCH = 1, MAX_BATCH = 1000;
    public static final double MAX_LEARNING_RATE = 1.0;
    public static final int MIN_TRIALS = 1, MAX_TRIALS = 10;
    public static final int DEFAULT_NEURONS = 64;
    public static final int DEFAULT_HIDDEN_LAYERS = 1;

    /** Defaults: 5 epochs, batch size 32, learning rate 0.1. */
    public static final TrainingSettings DEFAULT_TRAINING = new TrainingSettings(5, 32, 0.1);

    /** Problems with {@code settings} under the user-facing limits; empty if valid. */
    public static List<String> problems(int epochs, int batchSize, double learningRate) {
        List<String> problems = new ArrayList<>();
        if (epochs < MIN_EPOCHS || epochs > MAX_EPOCHS) {
            problems.add("Epochs must be between " + MIN_EPOCHS + " and " + MAX_EPOCHS + ".");
        }
        if (batchSize < MIN_BATCH || batchSize > MAX_BATCH) {
            problems.add("Batch size must be between " + MIN_BATCH + " and " + MAX_BATCH + ".");
        }
        if (!(learningRate > 0) || learningRate > MAX_LEARNING_RATE) {
            problems.add("Learning rate must be more than 0 and at most " + MAX_LEARNING_RATE + ".");
        }
        return problems;
    }

    /** @throws IllegalArgumentException if {@code settings} is outside the user-facing limits */
    public static void requireValid(TrainingSettings settings) {
        List<String> p = problems(settings.epochs(), settings.batchSize(), settings.learningRate());
        if (!p.isEmpty()) throw new IllegalArgumentException(String.join(" ", p));
    }
}
