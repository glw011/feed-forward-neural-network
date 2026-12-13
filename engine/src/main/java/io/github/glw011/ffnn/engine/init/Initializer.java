package io.github.glw011.ffnn.engine.init;

import java.util.random.RandomGenerator;

import io.github.glw011.ffnn.engine.core.Identified;

/** Chooses a layer's starting weights. Implementations must be stateless and thread-safe. */
public interface Initializer extends Identified {

    /**
     * Fills {@code weights[neuron][input]} with starting values.
     *
     * @param fanIn  number of inputs to the layer
     * @param fanOut number of neurons in the layer
     * @param rng    the run's seeded generator (the only source of randomness)
     */
    void initialize(double[][] weights, int fanIn, int fanOut, RandomGenerator rng);
}
