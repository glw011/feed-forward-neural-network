package io.github.glw011.ffnn.engine.loss;

import io.github.glw011.ffnn.engine.core.Registry;

/** Registry of the built-in loss functions. */
public final class Losses {
    private Losses() {}

    public static final Registry<Loss> REGISTRY = new Registry<Loss>("loss")
            .register(CrossEntropy.ID, () -> CrossEntropy.INSTANCE);

    public static Loss get(String id) {
        return REGISTRY.create(id);
    }
}
