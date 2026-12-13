package io.github.glw011.ffnn.engine.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

class NetworkStructureTest {

    @Test
    void describesAndCountsParameters() {
        NetworkStructure s = NetworkStructure.of(784, new int[] {64, 32}, 10);
        assertThat(s.describe()).isEqualTo("784-64-32-10");
        assertThat(s.layerCount()).isEqualTo(3);
        assertThat(s.parameterCount()).isEqualTo(64L * 785 + 32 * 65 + 10 * 33);
        assertThat(NetworkStructure.of(784, new int[0], 10).describe()).isEqualTo("784-10");
    }

    @Test
    void hiddenSizesAreImmutable() {
        NetworkStructure s = NetworkStructure.of(4, List.of(3), 2);
        assertThatThrownBy(() -> s.hiddenSizes().add(5)).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void rejectsInvalidShapesWithClearMessages() {
        assertThatThrownBy(() -> NetworkStructure.of(0, new int[0], 10)).hasMessageContaining("Input size");
        assertThatThrownBy(() -> NetworkStructure.of(4, new int[0], 1)).hasMessageContaining("Output size");
        assertThatThrownBy(() -> NetworkStructure.of(4, new int[] {3, 0}, 2)).hasMessageContaining("Hidden layer 2");
        assertThatThrownBy(() -> NetworkStructure.of(4, new int[] {2000}, 2)).hasMessageContaining("1-1024");
        assertThatThrownBy(() -> NetworkStructure.of(4, Collections.nCopies(21, 8), 2)).hasMessageContaining("at most 20");
        assertThatThrownBy(() -> new NetworkStructure(4, List.of(), 2, "tanh", "softmax", "cross_entropy", "he_normal", "xavier_normal"))
                .hasMessageContaining("Unknown activation 'tanh'");
    }

    @Test
    void allowsTheLimits() {
        assertThat(NetworkStructure.of(4, Collections.nCopies(20, 1024), 2).hiddenLayerCount()).isEqualTo(20);
    }
}
