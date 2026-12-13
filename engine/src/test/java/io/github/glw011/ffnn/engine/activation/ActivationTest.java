package io.github.glw011.ffnn.engine.activation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class ActivationTest {

    static Stream<Activation> all() {
        return Activations.REGISTRY.ids().stream().map(Activations::get);
    }

    @Test
    void reluKnownValues() {
        double[] out = new double[3];
        Relu.INSTANCE.apply(new double[] {-2, 0, 3}, out);
        assertThat(out).containsExactly(0, 0, 3);
    }

    @Test
    void sigmoidKnownValuesAndNoOverflow() {
        double[] out = new double[3];
        Sigmoid.INSTANCE.apply(new double[] {0, -1000, 1000}, out);
        assertThat(out[0]).isEqualTo(0.5);
        assertThat(out[1]).isCloseTo(0.0, within(1e-12));
        assertThat(out[2]).isCloseTo(1.0, within(1e-12));
    }

    @Test
    void softmaxSumsToOneAndIsStableForHugeLogits() {
        double[] out = new double[3];
        Softmax.INSTANCE.apply(new double[] {1000, 1001, 1002}, out);
        assertThat(out[0] + out[1] + out[2]).isCloseTo(1.0, within(1e-12));
        for (double v : out) assertThat(v).isFinite();
        // same as softmax of {0, 1, 2}
        assertThat(out[2]).isCloseTo(Math.exp(2) / (1 + Math.E + Math.exp(2)), within(1e-12));
    }

    /** backward() must equal the numerical derivative of L(z) = sum_i g_i * f(z)_i. */
    @ParameterizedTest
    @MethodSource("all")
    void backwardMatchesFiniteDifferences(Activation f) {
        double[] z = {-1.3, -0.2, 0.4, 1.7, 2.5};   // avoid z = 0, where ReLU is not differentiable
        double[] g = {0.3, -1.1, 0.7, 0.2, -0.5};
        int n = z.length;
        double[] a = new double[n];
        f.apply(z, a);
        double[] analytic = new double[n];
        f.backward(z, a, g, analytic);

        double h = 1e-6;
        for (int i = 0; i < n; i++) {
            double[] zp = z.clone(), zm = z.clone();
            zp[i] += h;
            zm[i] -= h;
            double numeric = (weighted(f, zp, g) - weighted(f, zm, g)) / (2 * h);
            assertThat(analytic[i]).as("%s d/dz[%d]", f.id(), i).isCloseTo(numeric, within(1e-7));
        }
    }

    private static double weighted(Activation f, double[] z, double[] g) {
        double[] a = new double[z.length];
        f.apply(z, a);
        double s = 0;
        for (int i = 0; i < a.length; i++) s += g[i] * a[i];
        return s;
    }
}
