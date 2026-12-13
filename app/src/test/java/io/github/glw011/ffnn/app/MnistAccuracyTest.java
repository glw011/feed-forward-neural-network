package io.github.glw011.ffnn.app;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.data.DatasetSamples;
import io.github.glw011.ffnn.data.BundledDatasets;
import io.github.glw011.ffnn.engine.core.CancellationToken;
import io.github.glw011.ffnn.engine.eval.Evaluator;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.EpochMetrics;
import io.github.glw011.ffnn.engine.train.Trainer;
import io.github.glw011.ffnn.engine.train.TrainingListener;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

/**
 * Full MNIST runs (tagged "slow"; run with {@code ./gradlew slowTest}). These prove the engine is
 * good enough for the experiment before the GUI depends on it.
 */
@Tag("slow")
class MnistAccuracyTest {
    /** SPEC FR-23 defaults. */
    static final TrainingSettings DEFAULTS = new TrainingSettings(5, 32, 0.1);

    @Test
    void defaultNetworkReachesAtLeast95Percent() {
        Network network = Network.create(NetworkStructure.of(784, List.of(64), 10), 42);
        long start = System.nanoTime();
        List<EpochMetrics> epochs = new Trainer().train(network, new DatasetSamples(BundledDatasets.mnistTraining()),
                DEFAULTS, 42, TrainingListener.NONE, CancellationToken.NONE);
        double trainSeconds = (System.nanoTime() - start) / 1e9;
        TestResult result = Evaluator.evaluate(network, new DatasetSamples(BundledDatasets.mnistTest()));

        epochs.forEach(m -> System.out.printf("epoch %d: loss %.4f, train accuracy %.2f%%, %.1f s%n",
                m.epoch(), m.trainLoss(), m.trainAccuracy() * 100, m.seconds()));
        System.out.printf("784-64-10 defaults: test accuracy %.2f%% after %.1f s of training%n",
                result.accuracy() * 100, trainSeconds);
        assertThat(result.accuracy()).as("test accuracy").isGreaterThanOrEqualTo(0.95);
    }

    /** EN-9: one epoch of 784-64-64-10 should take at most 30 s on the development machine. */
    @Test
    void benchmarkOneEpochOfTwoHiddenLayers() {
        Network network = Network.create(NetworkStructure.of(784, List.of(64, 64), 10), 1);
        List<EpochMetrics> epochs = new Trainer().train(network, new DatasetSamples(BundledDatasets.mnistTraining()),
                new TrainingSettings(1, 32, 0.1), 1, TrainingListener.NONE, CancellationToken.NONE);
        System.out.printf("EN-9 benchmark: one epoch of 784-64-64-10 took %.1f s%n", epochs.get(0).seconds());
        // CI runners vary, so only a generous bound is enforced here; the 30 s target is checked on the dev machine.
        assertThat(epochs.get(0).seconds()).isLessThan(120);
    }
}
