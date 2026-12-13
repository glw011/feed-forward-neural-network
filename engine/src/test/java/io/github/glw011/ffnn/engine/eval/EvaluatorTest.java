package io.github.glw011.ffnn.engine.eval;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.engine.core.CancellationToken;
import io.github.glw011.ffnn.engine.core.CancelledException;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.Samples;

class EvaluatorTest {

    /**
     * 3 inputs -> 3 classes with no hidden layers and identity weights: the network always guesses
     * the index of the largest input.
     */
    private static Network identityNetwork() {
        return Network.fromParameters(NetworkStructure.of(3, List.of(), 3),
                new double[][][] {{{1, 0, 0}, {0, 1, 0}, {0, 0, 1}}}, new double[][] {{0, 0, 0}});
    }

    private static double[] oneHot(int k) {
        double[] t = new double[3];
        t[k] = 1;
        return t;
    }

    @Test
    void countsEverythingExactly() {
        double[][] x = {
                {5, 0, 0},   // true 0, guess 0
                {0, 5, 0},   // true 1, guess 1
                {0, 0, 5},   // true 2, guess 0 -> wrong
                {5, 0, 0},   // true 0, guess 0
                {0, 5, 0},   // true 2, guess 1 -> wrong
        };
        double[][] t = {oneHot(0), oneHot(1), oneHot(0), oneHot(0), oneHot(2)};
        // sample 2: true label is 0 but input points at 2
        TestResult r = Evaluator.evaluate(identityNetwork(), new Samples(x, t));

        assertThat(r.total()).isEqualTo(5);
        assertThat(r.correct()).isEqualTo(3);
        assertThat(r.accuracy()).isCloseTo(0.6, within(1e-12));
        assertThat(r.perClassTotal()).containsExactly(3, 1, 1);
        assertThat(r.perClassCorrect()).containsExactly(2, 1, 0);
        assertThat(r.classAccuracy(0)).isCloseTo(2.0 / 3, within(1e-12));
        assertThat(r.confusion()[0]).containsExactly(2, 0, 1);
        assertThat(r.confusion()[2]).containsExactly(0, 1, 0);
        assertThat(Arrays.stream(r.confusion()).flatMapToInt(Arrays::stream).sum()).isEqualTo(5);

        assertThat(r.misclassifications()).extracting(Misclassification::index).containsExactly(2, 4);
        Misclassification m = r.misclassifications().get(0);
        assertThat(m.trueLabel()).isEqualTo(0);
        assertThat(m.predictedLabel()).isEqualTo(2);
        assertThat(m.probabilities()).hasSize(3);
        assertThat(m.confidence()).isGreaterThan(0.9);
        assertThat(r.correctIndices()).containsExactly(0, 1, 3);
    }

    @Test
    void classWithNoSamplesHasNaNAccuracy() {
        TestResult r = Evaluator.evaluate(identityNetwork(), new Samples(new double[][] {{1, 0, 0}}, new double[][] {oneHot(0)}));
        assertThat(r.classAccuracy(1)).isNaN();
    }

    @Test
    void reportsProgressAndCanBeCancelled() {
        int n = 1000;
        double[][] x = new double[n][];
        double[][] t = new double[n][];
        for (int i = 0; i < n; i++) { x[i] = new double[] {1, 0, 0}; t[i] = oneHot(0); }
        Samples s = new Samples(x, t);

        List<Integer> progress = new ArrayList<>();
        Evaluator.evaluate(identityNetwork(), s, (done, total) -> progress.add(done), CancellationToken.NONE);
        assertThat(progress).startsWith(0).endsWith(n);

        CancellationToken token = new CancellationToken();
        assertThatThrownBy(() -> Evaluator.evaluate(identityNetwork(), s, (done, total) -> {
            if (done > 0) token.cancel();
        }, token)).isInstanceOf(CancelledException.class);
    }

    @Test
    void rejectsMismatchedSamples() {
        assertThatThrownBy(() -> Evaluator.evaluate(identityNetwork(),
                new Samples(new double[][] {{1, 0}}, new double[][] {oneHot(0)}))).hasMessageContaining("don't match");
    }
}
