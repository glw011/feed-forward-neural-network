package io.github.glw011.ffnn.cli.legacy;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class NeuralNetworkTest {

    @Test
    void defaultNetworkIsTheMnistShape() {
        NeuralNetwork n = NeuralNetwork.defaultMnistNetwork().network();
        assertThat(n.structure().layerSize(n.structure().layerCount() - 1)).isEqualTo(10);
        assertThat(n.structure().layerInputSize(0)).isEqualTo(784);
    }

    @Test
    void sizesCanBeAdjustedBeforeBuilding() {
        NeuralNetwork n = new NeuralNetwork("t", new NetworkConfig(4, 2, new int[] {3, 5}, 1, 1, 0.1));
        n.adjustInputSize(6);
        n.adjustOutputSize(7);
        assertThat(n.structure().hiddenLayerCount()).isEqualTo(2);
        assertThat(n.structure().layerInputSize(0)).isEqualTo(6);
        assertThat(n.structure().layerSize(n.structure().layerCount() - 1)).isEqualTo(7);
    }
}
