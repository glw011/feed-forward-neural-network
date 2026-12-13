package io.github.glw011.ffnn.engine.init;

import io.github.glw011.ffnn.engine.core.Registry;

/** Registry of the built-in weight initializers. */
public final class Initializers {
    private Initializers() {}

    public static final Registry<Initializer> REGISTRY = new Registry<Initializer>("initializer")
            .register(HeNormal.ID, () -> HeNormal.INSTANCE)
            .register(XavierNormal.ID, () -> XavierNormal.INSTANCE);

    public static Initializer get(String id) {
        return REGISTRY.create(id);
    }
}
