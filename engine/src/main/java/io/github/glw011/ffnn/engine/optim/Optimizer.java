package io.github.glw011.ffnn.engine.optim;

import io.github.glw011.ffnn.engine.core.Identified;

/**
 * Updates weights from gradients. A new instance is created for every training run (see
 * {@link Optimizers}), so implementations may keep per-layer state (e.g. momentum) keyed by layer index.
 */
public interface Optimizer extends Identified {

    /**
     * Applies one update to a layer.
     *
     * @param layer        index of the layer (0 = first layer after the input)
     * @param weights      {@code [neuron][input]}, updated in place
     * @param biases       updated in place
     * @param weightGrads  batch-averaged loss gradient for each weight
     * @param biasGrads    batch-averaged loss gradient for each bias
     * @param learningRate step size
     */
    void update(int layer, double[][] weights, double[] biases,
                double[][] weightGrads, double[] biasGrads, double learningRate);
}
