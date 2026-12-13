package io.github.glw011.ffnn.engine.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;

class NetworkTest {

    /** 2 inputs -> 2 ReLU -> 2 softmax, with hand-picked weights. */
    @Test
    void forwardPassWithKnownWeights() {
        NetworkStructure s = NetworkStructure.of(2, List.of(2), 2);
        Network n = Network.fromParameters(s,
                new double[][][] {
                        {{1, -1}, {0.5, 0.5}},   // hidden
                        {{1, 0}, {0, 2}}         // output
                },
                new double[][] {{0, -1}, {0, 0}});
        // input (2, 1): hidden z = (1, 0.5) -> relu (1, 0.5); output z = (1, 1) -> softmax (0.5, 0.5)
        Prediction p = n.predict(new double[] {2, 1});
        assertThat(n.layer(0).activations()).containsExactly(1.0, 0.5);
        assertThat(p.probabilities()[0]).isCloseTo(0.5, within(1e-12));
        assertThat(p.probabilities()[1]).isCloseTo(0.5, within(1e-12));
        assertThat(p.label()).isZero();   // first index wins ties

        // input (0, 3): hidden z = (-3, 0.5) -> (0, 0.5); output z = (0, 1)
        p = n.predict(new double[] {0, 3});
        assertThat(p.label()).isEqualTo(1);
        assertThat(p.confidence()).isCloseTo(Math.E / (1 + Math.E), within(1e-12));
    }

    @Test
    void zeroHiddenLayersWorks() {
        Network n = Network.create(NetworkStructure.of(3, new int[0], 4), 1);
        assertThat(n.layerCount()).isEqualTo(1);
        double[] out = n.forward(new double[] {0.1, 0.2, 0.3});
        assertThat(out).hasSize(4);
        assertThat(out[0] + out[1] + out[2] + out[3]).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void seededInitIsReproducibleAndBiasesStartAtZero() {
        NetworkStructure s = NetworkStructure.of(10, new int[] {8, 6}, 3);
        Network a = Network.create(s, 99), b = Network.create(s, 99), c = Network.create(s, 100);
        for (int l = 0; l < a.layerCount(); l++) {
            assertThat(a.layer(l).weights()).isDeepEqualTo(b.layer(l).weights());
            assertThat(a.layer(l).biases()).containsOnly(0.0);
        }
        assertThat(a.layer(0).weights()[0]).isNotEqualTo(c.layer(0).weights()[0]);
    }

    @Test
    void copiesAreIndependent() {
        Network a = Network.create(NetworkStructure.of(3, new int[] {2}, 2), 5);
        Network b = a.copy();
        assertThat(b.layer(0).weights()).isDeepEqualTo(a.layer(0).weights());
        b.layer(0).weights()[0][0] += 1;
        assertThat(b.layer(0).weights()[0][0]).isNotEqualTo(a.layer(0).weights()[0][0]);
        a.copyParametersFrom(b);
        assertThat(a.layer(0).weights()[0][0]).isEqualTo(b.layer(0).weights()[0][0]);
    }

    @Test
    void rejectsMismatchedParametersAndInputs() {
        NetworkStructure s = NetworkStructure.of(2, List.of(2), 2);
        assertThatThrownBy(() -> Network.fromParameters(s, new double[][][] {{{1, 1}, {1, 1}}}, new double[][] {{0, 0}}))
                .hasMessageContaining("2 layers");
        assertThatThrownBy(() -> Network.create(s, 1).forward(new double[3])).hasMessageContaining("Expected 2 inputs");
        Network other = Network.create(NetworkStructure.of(2, List.of(3), 2), 1);
        assertThatThrownBy(() -> Network.create(s, 1).copyParametersFrom(other)).hasMessageContaining("different structures");
    }
}
