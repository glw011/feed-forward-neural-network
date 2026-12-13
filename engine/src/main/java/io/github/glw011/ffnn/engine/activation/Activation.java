package io.github.glw011.ffnn.engine.activation;

import io.github.glw011.ffnn.engine.core.Identified;

/**
 * A layer activation function. Implementations work on caller-owned arrays so the training loop
 * does not allocate per sample. Implementations must be stateless and thread-safe.
 */
public interface Activation extends Identified {

    /** Computes activations: {@code out[i] = f(z)[i]}. {@code out} and {@code z} have the same length. */
    void apply(double[] z, double[] out);

    /**
     * Back-propagates through the activation: given the pre-activations {@code z}, the activations
     * {@code a = f(z)}, and the loss gradient with respect to the activations {@code gradA}, writes the
     * loss gradient with respect to the pre-activations into {@code gradZ}.
     */
    void backward(double[] z, double[] a, double[] gradA, double[] gradZ);
}
