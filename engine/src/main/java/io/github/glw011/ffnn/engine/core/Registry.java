package io.github.glw011.ffnn.engine.core;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Maps stable ids to factories for pluggable engine components (activations, losses, initializers,
 * optimizers). Adding a new component means registering one factory; no other code changes.
 *
 * <p>Factories are used (instead of instances) so stateful components such as optimizers get a fresh
 * instance per training run. Stateless components may return a shared singleton.
 *
 * @param <T> the component type
 */
public final class Registry<T extends Identified> {
    private final String kind;
    private final Map<String, Supplier<? extends T>> factories = new LinkedHashMap<>();

    /** @param kind human-readable name of the component type, used in error messages (e.g. "activation") */
    public Registry(String kind) {
        this.kind = Objects.requireNonNull(kind);
    }

    /**
     * Registers a factory under {@code id}.
     *
     * @throws IllegalArgumentException if the id is already registered or the factory's product has a different id
     */
    public synchronized Registry<T> register(String id, Supplier<? extends T> factory) {
        Objects.requireNonNull(id);
        Objects.requireNonNull(factory);
        if (factories.containsKey(id)) {
            throw new IllegalArgumentException("A " + kind + " with id '" + id + "' is already registered");
        }
        String actual = factory.get().id();
        if (!id.equals(actual)) {
            throw new IllegalArgumentException(
                    "Registered " + kind + " id '" + id + "' does not match the component's id '" + actual + "'");
        }
        factories.put(id, factory);
        return this;
    }

    /**
     * Creates the component registered under {@code id}.
     *
     * @throws IllegalArgumentException naming the known ids if {@code id} is unknown
     */
    public synchronized T create(String id) {
        Supplier<? extends T> factory = factories.get(id);
        if (factory == null) {
            throw new IllegalArgumentException(
                    "Unknown " + kind + " '" + id + "'. Known " + kind + "s: " + String.join(", ", factories.keySet()));
        }
        return factory.get();
    }

    public synchronized boolean contains(String id) {
        return factories.containsKey(id);
    }

    /** Registered ids, in registration order. */
    public synchronized Set<String> ids() {
        return Collections.unmodifiableSet(new java.util.LinkedHashSet<>(factories.keySet()));
    }
}
