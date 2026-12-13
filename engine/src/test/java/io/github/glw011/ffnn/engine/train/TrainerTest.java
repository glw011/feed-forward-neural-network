package io.github.glw011.ffnn.engine.train;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.engine.core.CancellationToken;
import io.github.glw011.ffnn.engine.core.CancelledException;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;

class TrainerTest {

    /** XOR, repeated so batches have something to shuffle. Two classes, one-hot. */
    static Samples xor(int copies) {
        double[][] base = {{0, 0}, {0, 1}, {1, 0}, {1, 1}};
        int[] label = {0, 1, 1, 0};
        double[][] x = new double[4 * copies][];
        double[][] t = new double[4 * copies][2];
        for (int c = 0; c < copies; c++) {
            for (int k = 0; k < 4; k++) {
                x[c * 4 + k] = base[k].clone();
                t[c * 4 + k][label[k]] = 1.0;
            }
        }
        return new Samples(x, t);
    }

    @Test
    void learnsXor() {
        Network n = Network.create(NetworkStructure.of(2, List.of(8), 2), 1);
        List<EpochMetrics> m = new Trainer().train(n, xor(25), new TrainingSettings(100, 4, 0.1), 1,
                TrainingListener.NONE, CancellationToken.NONE);
        assertThat(m).hasSize(100);
        assertThat(m.get(99).trainLoss()).isLessThan(m.get(0).trainLoss());
        assertThat(m.get(99).trainAccuracy()).isGreaterThanOrEqualTo(0.99);
        assertThat(n.predict(new double[] {0, 1}).label()).isEqualTo(1);
        assertThat(n.predict(new double[] {1, 1}).label()).isEqualTo(0);
    }

    @Test
    void sameSeedGivesBitIdenticalWeights() {
        NetworkStructure s = NetworkStructure.of(2, List.of(6, 4), 2);
        Network a = Network.create(s, 5), b = Network.create(s, 5);
        TrainingSettings settings = new TrainingSettings(5, 3, 0.2);
        new Trainer().train(a, xor(10), settings, 77, TrainingListener.NONE, CancellationToken.NONE);
        new Trainer().train(b, xor(10), settings, 77, TrainingListener.NONE, CancellationToken.NONE);
        for (int l = 0; l < a.layerCount(); l++) {
            assertThat(a.layer(l).weights()).isDeepEqualTo(b.layer(l).weights());
            assertThat(a.layer(l).biases()).isEqualTo(b.layer(l).biases());
        }
        Network c = Network.create(s, 5);
        new Trainer().train(c, xor(10), settings, 78, TrainingListener.NONE, CancellationToken.NONE);
        assertThat(c.layer(0).weights()[0]).isNotEqualTo(a.layer(0).weights()[0]);
    }

    @Test
    void lastPartialBatchIsIncludedAndListenerSeesEveryBatch() {
        List<String> events = new ArrayList<>();
        Network n = Network.create(NetworkStructure.of(2, List.of(3), 2), 1);
        new Trainer().train(n, xor(2) /* 8 samples */, new TrainingSettings(2, 3, 0.1), 1, new TrainingListener() {
            @Override public void onBatch(int epoch, int batch, int count) { events.add(epoch + ":" + batch + "/" + count); }
            @Override public void onEpochEnd(EpochMetrics m) { events.add("end" + m.epoch()); }
        }, CancellationToken.NONE);
        assertThat(events).containsExactly("1:1/3", "1:2/3", "1:3/3", "end1", "2:1/3", "2:2/3", "2:3/3", "end2");
    }

    @Test
    void cancellationStopsBeforeTheNextBatch() {
        CancellationToken token = new CancellationToken();
        List<Integer> batches = new ArrayList<>();
        Network n = Network.create(NetworkStructure.of(2, List.of(3), 2), 1);
        assertThatThrownBy(() -> new Trainer().train(n, xor(25), new TrainingSettings(10, 4, 0.1), 1,
                new TrainingListener() {
                    @Override public void onBatch(int epoch, int batch, int count) {
                        batches.add(batch);
                        if (batch == 3) token.cancel();
                    }
                }, token)).isInstanceOf(CancelledException.class);
        assertThat(batches).containsExactly(1, 2, 3);
    }

    @Test
    void nanGuardTriggersOnAbsurdLearningRate() {
        Network n = Network.create(NetworkStructure.of(2, List.of(8, 8), 2), 1);
        assertThatThrownBy(() -> new Trainer().train(n, xor(25), new TrainingSettings(5, 4, 1e300), 1,
                TrainingListener.NONE, CancellationToken.NONE))
                .isInstanceOf(TrainingUnstableException.class)
                .hasMessageContaining("smaller learning rate");
    }

    @Test
    void rejectsMismatchedSamplesAndBadSettings() {
        Network n = Network.create(NetworkStructure.of(3, List.of(3), 2), 1);
        assertThatThrownBy(() -> new Trainer().train(n, xor(1), new TrainingSettings(1, 1, 0.1), 1,
                TrainingListener.NONE, CancellationToken.NONE)).hasMessageContaining("don't match");
        assertThatThrownBy(() -> new TrainingSettings(0, 1, 0.1)).hasMessageContaining("Epochs");
        assertThatThrownBy(() -> new TrainingSettings(1, 0, 0.1)).hasMessageContaining("Batch size");
        assertThatThrownBy(() -> new TrainingSettings(1, 1, 0)).hasMessageContaining("Learning rate");
    }
}
