package io.github.glw011.ffnn.engine.activation;

import io.github.glw011.ffnn.engine.core.Registry;

/** Registry of the built-in activations. Register new ones here (or at startup) to make them available. */
public final class Activations {
    private Activations() {}

    public static final Registry<Activation> REGISTRY = new Registry<Activation>("activation")
            .register(Relu.ID, () -> Relu.INSTANCE)
            .register(Sigmoid.ID, () -> Sigmoid.INSTANCE)
            .register(Softmax.ID, () -> Softmax.INSTANCE);

    public static Activation get(String id) {
        return REGISTRY.create(id);
    }
}
