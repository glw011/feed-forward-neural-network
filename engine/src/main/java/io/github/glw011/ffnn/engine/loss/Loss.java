package io.github.glw011.ffnn.engine.loss;

import io.github.glw011.ffnn.engine.activation.Activation;
import io.github.glw011.ffnn.engine.core.Identified;

/**
 * A loss function comparing the network's output with the target (one-hot) vector.
 * Implementations must be stateless and thread-safe.
 */
public interface Loss extends Identified {

    /** The loss value for one sample. */
    double value(double[] output, double[] target);

    /** Writes the gradient of the loss with respect to the network's output into {@code gradOutput}. */
    void gradient(double[] output, double[] target, double[] gradOutput);

    /**
     * Whether this loss has a simpler, numerically safer combined gradient with the given output
     * activation (e.g. cross-entropy with softmax). The trainer uses {@link #fusedGradient} when true.
     */
    default boolean fusesWith(Activation outputActivation) {
        return false;
    }

    /**
     * Writes the loss gradient with respect to the output layer's pre-activations directly.
     * Only called when {@link #fusesWith} returned true.
     */
    default void fusedGradient(double[] output, double[] target, double[] gradZ) {
        throw new UnsupportedOperationException(id() + " has no fused gradient");
    }
}
