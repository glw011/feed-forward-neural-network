package io.github.glw011.ffnn.engine.optim;

import io.github.glw011.ffnn.engine.core.Registry;

/** Registry of the built-in optimizers. {@link #create} returns a fresh instance per training run. */
public final class Optimizers {
    private Optimizers() {}

    public static final Registry<Optimizer> REGISTRY = new Registry<Optimizer>("optimizer")
            .register(Sgd.ID, Sgd::new);

    public static Optimizer create(String id) {
        return REGISTRY.create(id);
    }
}
