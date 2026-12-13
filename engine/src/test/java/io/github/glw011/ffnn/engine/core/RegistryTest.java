package io.github.glw011.ffnn.engine.core;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.engine.activation.Activations;
import io.github.glw011.ffnn.engine.init.Initializers;
import io.github.glw011.ffnn.engine.loss.Losses;
import io.github.glw011.ffnn.engine.optim.Optimizers;

class RegistryTest {

    record Thing(String id) implements Identified {}

    @Test
    void builtInsAreRegistered() {
        assertThat(Activations.REGISTRY.ids()).containsExactly("relu", "sigmoid", "softmax");
        assertThat(Losses.REGISTRY.ids()).containsExactly("cross_entropy");
        assertThat(Initializers.REGISTRY.ids()).containsExactly("he_normal", "xavier_normal");
        assertThat(Optimizers.REGISTRY.ids()).containsExactly("sgd");
    }

    @Test
    void unknownIdNamesKnownIds() {
        assertThatThrownBy(() -> Activations.get("tanh"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown activation 'tanh'")
                .hasMessageContaining("relu, sigmoid, softmax");
    }

    @Test
    void duplicateAndMismatchedIdsAreRejected() {
        Registry<Thing> r = new Registry<Thing>("thing").register("a", () -> new Thing("a"));
        assertThatThrownBy(() -> r.register("a", () -> new Thing("a"))).hasMessageContaining("already registered");
        assertThatThrownBy(() -> r.register("b", () -> new Thing("c"))).hasMessageContaining("does not match");
        assertThat(r.contains("a")).isTrue();
    }

    @Test
    void optimizersAreFreshInstancesPerRun() {
        assertThat(Optimizers.create("sgd")).isNotSameAs(Optimizers.create("sgd"));
    }
}
