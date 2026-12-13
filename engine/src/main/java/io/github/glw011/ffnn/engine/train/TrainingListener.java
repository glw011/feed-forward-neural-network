package io.github.glw011.ffnn.engine.train;

/**
 * Receives progress from the {@link Trainer} on the training thread. Implementations should return
 * quickly; a UI should hand events to its own thread.
 */
public interface TrainingListener {
    TrainingListener NONE = new TrainingListener() {};

    /** Called after each batch's weight update. {@code batch} is 1-based. */
    default void onBatch(int epoch, int batch, int batchCount) {}

    /**
     * Called at the end of each epoch, after the last update. Extra per-epoch work (such as measuring
     * test accuracy) can run here; the network is not modified until this returns.
     */
    default void onEpochEnd(EpochMetrics metrics) {}
}
