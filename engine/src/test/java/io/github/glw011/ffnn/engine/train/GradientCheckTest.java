package io.github.glw011.ffnn.engine.train;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.random.RandomGenerator;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import io.github.glw011.ffnn.engine.core.Rng;
import io.github.glw011.ffnn.engine.model.DenseLayer;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;

/**
 * EN-6: back-propagation must agree with finite differences of the loss for every weight and bias.
 */
class GradientCheckTest {

    static Stream<Arguments> structures() {
        return Stream.of(
                Arguments.of("two hidden layers", NetworkStructure.of(4, List.of(5, 3), 3)),
                Arguments.of("no hidden layers", NetworkStructure.of(4, List.of(), 3)),
                Arguments.of("one hidden layer", NetworkStructure.of(6, List.of(7), 4)),
                // non-fused path: sigmoid output with cross-entropy uses loss.gradient + activation.backward
                Arguments.of("sigmoid output (unfused)", new NetworkStructure(4, List.of(5), 3,
                        "relu", "sigmoid", "cross_entropy", "he_normal", "xavier_normal")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("structures")
    void backpropMatchesFiniteDifferences(String name, NetworkStructure structure) {
        Network network = Network.create(structure, 11);
        RandomGenerator rng = Rng.create(3);
        // non-zero biases so ReLU units aren't all exactly at a kink
        for (int l = 0; l < network.layerCount(); l++) {
            double[] b = network.layer(l).biases();
            for (int i = 0; i < b.length; i++) b[i] = rng.nextGaussian() * 0.1;
        }
        int samples = 3;
        double[][] x = new double[samples][structure.inputSize()];
        double[][] t = new double[samples][structure.outputSize()];
        for (int s = 0; s < samples; s++) {
            for (int j = 0; j < x[s].length; j++) x[s][j] = rng.nextGaussian();
            t[s][rng.nextInt(structure.outputSize())] = 1.0;
        }

        Gradients grads = new Gradients(structure);
        Backprop backprop = new Backprop(network);
        for (int s = 0; s < samples; s++) backprop.accumulate(x[s], t[s], grads);
        grads.scale(1.0 / samples);

        double h = 1e-6;
        double worst = 0;
        for (int l = 0; l < network.layerCount(); l++) {
            DenseLayer layer = network.layer(l);
            for (int i = 0; i < layer.size(); i++) {
                for (int j = 0; j < layer.inputSize(); j++) {
                    double[] row = layer.weights()[i];
                    double numeric = numericGradient(network, x, t, row, j, h);
                    worst = Math.max(worst, relativeError(grads.weights(l)[i][j], numeric));
                }
                double numeric = numericGradient(network, x, t, layer.biases(), i, h);
                worst = Math.max(worst, relativeError(grads.biases(l)[i], numeric));
            }
        }
        assertThat(worst).as("worst relative error").isLessThan(1e-5);
    }

    private static double numericGradient(Network n, double[][] x, double[][] t, double[] param, int k, double h) {
        double saved = param[k];
        param[k] = saved + h;
        double plus = meanLoss(n, x, t);
        param[k] = saved - h;
        double minus = meanLoss(n, x, t);
        param[k] = saved;
        return (plus - minus) / (2 * h);
    }

    private static double meanLoss(Network n, double[][] x, double[][] t) {
        double sum = 0;
        for (int s = 0; s < x.length; s++) sum += n.loss().value(n.forward(x[s]), t[s]);
        return sum / x.length;
    }

    private static double relativeError(double a, double b) {
        double denom = Math.max(Math.abs(a) + Math.abs(b), 1e-8);
        return Math.abs(a - b) / denom;
    }
}
