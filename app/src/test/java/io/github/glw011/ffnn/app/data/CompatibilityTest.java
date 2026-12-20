package io.github.glw011.ffnn.app.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.data.DatasetMeta;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.data.RawData;
import io.github.glw011.ffnn.engine.eval.Evaluator;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;

class CompatibilityTest {
    private static final NetworkStructure MNIST_NET = NetworkStructure.of(784, List.of(64), 10);

    private static DatasetMeta meta(int inputSize, int classes) {
        return new DatasetMeta("d", DatasetRole.TEST, 5, inputSize, classes, null, "");
    }

    @Test
    void matchingSizesFit() {
        assertThat(Compatibility.check(meta(784, 10), MNIST_NET)).isEqualTo(Compatibility.OK);
        assertThat(Compatibility.OK.ok()).isTrue();
    }

    @Test
    void fewerClassesThanOutputsFit() {
        assertThat(Compatibility.check(meta(784, 9), MNIST_NET).ok()).isTrue();
    }

    @Test
    void wrongInputSizeDoesNot() {
        Compatibility c = Compatibility.check(meta(100, 10), MNIST_NET);
        assertThat(c.problem()).isEqualTo(Compatibility.Problem.INPUT_SIZE);
        assertThat(c.datasetValue()).isEqualTo(100);
        assertThat(c.networkValue()).isEqualTo(784);
        assertThat(c.explanation()).contains("100 numbers").contains("takes 784");
    }

    @Test
    void moreClassesThanOutputsDoNot() {
        Compatibility c = Compatibility.check(meta(784, 26), MNIST_NET);
        assertThat(c.problem()).isEqualTo(Compatibility.Problem.TOO_MANY_CLASSES);
        assertThat(c.ok()).isFalse();
        assertThat(c.explanation()).contains("26 different answers").contains("only give 10");
    }

    @Test
    void bundledSetsFitAnMnistNetwork() {
        DatasetLibrary library = new DatasetLibrary(java.nio.file.Path.of("unused"), java.nio.file.Path.of("unused"),
                java.time.Clock.systemUTC());
        assertThat(library.list()).allSatisfy(d -> assertThat(Compatibility.check(d, MNIST_NET).ok()).isTrue());
    }

    @Test
    void samplesCanPresentMoreClassesSoTheEngineAcceptsThem() throws Exception {
        RawData raw = new RawData(new byte[][] {{1, 2}, {3, 4}}, new int[] {0, 1}, null, null);
        Dataset twoClasses = Dataset.create("d", DatasetRole.TEST, "", raw, null, null);
        DatasetSamples samples = new DatasetSamples(twoClasses, 3);
        assertThat(samples.classCount()).isEqualTo(3);

        Network net = Network.create(NetworkStructure.of(2, List.of(), 3), 1L);
        assertThat(Evaluator.evaluate(net, samples).total()).isEqualTo(2);
        assertThatThrownBy(() -> new DatasetSamples(twoClasses, 1)).isInstanceOf(IllegalArgumentException.class);
    }
}
