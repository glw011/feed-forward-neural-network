package io.github.glw011.ffnn.engine.loss;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.engine.activation.Relu;
import io.github.glw011.ffnn.engine.activation.Softmax;

class CrossEntropyTest {
    private final Loss ce = Losses.get(CrossEntropy.ID);

    @Test
    void knownValue() {
        assertThat(ce.value(new double[] {0.7, 0.2, 0.1}, new double[] {1, 0, 0}))
                .isCloseTo(-Math.log(0.7), within(1e-12));
    }

    @Test
    void zeroProbabilityGivesFiniteLoss() {
        assertThat(ce.value(new double[] {0.0, 1.0}, new double[] {1, 0})).isFinite();
    }

    @Test
    void fusesOnlyWithSoftmax() {
        assertThat(ce.fusesWith(Softmax.INSTANCE)).isTrue();
        assertThat(ce.fusesWith(Relu.INSTANCE)).isFalse();
    }

    /** The fused gradient (a - t) must equal softmax.backward(loss.gradient). */
    @Test
    void fusedGradientEqualsComposedGradient() {
        double[] z = {0.5, -1.2, 2.0, 0.1};
        double[] t = {0, 0, 1, 0};
        double[] a = new double[4];
        Softmax.INSTANCE.apply(z, a);

        double[] gradA = new double[4];
        ce.gradient(a, t, gradA);
        double[] composed = new double[4];
        Softmax.INSTANCE.backward(z, a, gradA, composed);

        double[] fused = new double[4];
        ce.fusedGradient(a, t, fused);
        for (int i = 0; i < 4; i++) assertThat(fused[i]).isCloseTo(composed[i], within(1e-12));
    }
}
