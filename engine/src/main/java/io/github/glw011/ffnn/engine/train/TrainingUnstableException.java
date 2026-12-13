package io.github.glw011.ffnn.engine.train;

/**
 * Training produced NaN or infinite values, usually because the learning rate is too large.
 * The network's weights are no longer usable.
 */
public final class TrainingUnstableException extends RuntimeException {
    private final int epoch;

    public TrainingUnstableException(int epoch) {
        super("Training became unstable in epoch " + epoch + " (numbers grew too large). Try a smaller learning rate.");
        this.epoch = epoch;
    }

    public int epoch() {
        return epoch;
    }
}
