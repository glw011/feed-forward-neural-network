package io.github.glw011.ffnn.app.document;

/** Whether a network's weights are ready to use. */
public enum TrainingStatus {
    /** Random starting weights; needs training before testing. */
    UNTRAINED,
    /** Trained with the network's current training settings. */
    TRAINED,
    /** Trained, but the training settings changed since; results come from the old settings (FR-48a). */
    NEEDS_RETRAINING,
    /** Weights were imported from a CSV file (FR-92). */
    TRAINED_IMPORTED;

    /** Whether the weights came from training or import (so testing and Try It make sense). */
    public boolean hasLearnedWeights() {
        return this != UNTRAINED;
    }
}
