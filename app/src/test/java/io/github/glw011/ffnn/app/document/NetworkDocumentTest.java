package io.github.glw011.ffnn.app.document;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

class NetworkDocumentTest {
    static final NetworkStructure STRUCTURE = NetworkStructure.of(4, List.of(3), 2);

    static NetworkDocument newDoc() {
        return NetworkDocument.createNew("Test Net", STRUCTURE, SettingsLimits.DEFAULT_TRAINING, 1);
    }

    static TrainingRun run(String id, int trial, TrainingSettings s) {
        return new TrainingRun(id, trial, 1, 7, s, Instant.now(), 1.0, List.of(), TrainingRun.Outcome.COMPLETED);
    }

    static TestRecord test(WeightsOrigin origin, double accuracy) {
        int correct = (int) Math.round(accuracy * 100);
        List<io.github.glw011.ffnn.engine.eval.Misclassification> wrong = new ArrayList<>();
        for (int i = correct; i < 100; i++) wrong.add(new io.github.glw011.ffnn.engine.eval.Misclassification(i, 0, 1, new double[] {0.4, 0.6}));
        TestResult r = new TestResult(100, new int[] {100, 0}, new int[] {correct, 0}, new int[][] {{correct, 100 - correct}, {0, 0}}, wrong);
        return new TestRecord(Instant.now(), "MNIST test", origin, 1, SettingsLimits.DEFAULT_TRAINING, r);
    }

    @Test
    void newDocumentIsUntrainedAndUnsaved() {
        NetworkDocument doc = newDoc();
        assertThat(doc.status()).isEqualTo(TrainingStatus.UNTRAINED);
        assertThat(doc.isDirty()).isTrue();
        assertThat(doc.weightsOrigin()).isNull();
        doc.markSaved();
        assertThat(doc.isDirty()).isFalse();
    }

    @Test
    void settingsChangeOnUntrainedNetworkStaysUntrained() {
        NetworkDocument doc = newDoc();
        doc.markSaved();
        SettingsChange change = doc.updateTrainingSettings(new TrainingSettings(10, 32, 0.1));
        assertThat(change.changes()).extracting(Object::toString).containsExactly("Epochs: 5 → 10");
        assertThat(doc.status()).isEqualTo(TrainingStatus.UNTRAINED);
        assertThat(doc.isDirty()).isTrue();
    }

    @Test
    void noRealChangeIsANoOp() {
        NetworkDocument doc = newDoc();
        doc.markSaved();
        assertThat(doc.updateTrainingSettings(new TrainingSettings(5, 32, 0.1)).isEmpty()).isTrue();
        assertThat(doc.isDirty()).isFalse();
    }

    @Test
    void settingsChangeOnTrainedNetworkNeedsRetrainingButKeepsWeightsAndHistory() {
        NetworkDocument doc = newDoc();
        TrainingRun r = run("run1", 1, doc.settings());
        doc.recordTrainingRun(r);
        Network trained = Network.create(STRUCTURE, 99);
        doc.applyTrainedWeights(trained, r.origin());
        doc.markSaved();
        double w = doc.network().layer(0).weights()[0][0];

        SettingsChange change = doc.updateTrainingSettings(new TrainingSettings(5, 64, 0.05));
        assertThat(change.changes()).extracting(Object::toString).containsExactly("Batch size: 32 → 64", "Learning rate: 0.1 → 0.05");
        assertThat(doc.status()).isEqualTo(TrainingStatus.NEEDS_RETRAINING);
        assertThat(doc.network().layer(0).weights()[0][0]).isEqualTo(w);
        assertThat(doc.history().trainingRuns()).hasSize(1);
        assertThat(doc.isDirty()).isTrue();
        // tests in this state use the settings that produced the weights, not the new ones
        assertThat(doc.settingsOfCurrentWeights()).isEqualTo(SettingsLimits.DEFAULT_TRAINING);
        assertThat(doc.settings().batchSize()).isEqualTo(64);
    }

    @Test
    void importedAndNeedsRetrainingStatusesAlsoBecomeNeedsRetraining() {
        NetworkDocument doc = newDoc();
        doc.applyImportedWeights(Network.create(STRUCTURE, 3), new WeightsImport(java.time.Instant.EPOCH, "w.csv"));
        assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED_IMPORTED);
        doc.updateTrainingSettings(new TrainingSettings(6, 32, 0.1));
        assertThat(doc.status()).isEqualTo(TrainingStatus.NEEDS_RETRAINING);
        doc.updateTrainingSettings(new TrainingSettings(7, 32, 0.1));
        assertThat(doc.status()).isEqualTo(TrainingStatus.NEEDS_RETRAINING);
    }

    @Test
    void retrainingAfterSettingsChangeMakesItTrainedAgain() {
        NetworkDocument doc = newDoc();
        doc.applyImportedWeights(Network.create(STRUCTURE, 3), new WeightsImport(java.time.Instant.EPOCH, "w.csv"));
        doc.updateTrainingSettings(new TrainingSettings(6, 32, 0.1));
        TrainingRun r = run("run2", 1, doc.settings());
        doc.recordTrainingRun(r);
        doc.applyTrainedWeights(Network.create(STRUCTURE, 4), r.origin());
        assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED);
        assertThat(doc.settingsOfCurrentWeights().epochs()).isEqualTo(6);
    }

    @Test
    void snapshotAndRestoreUndoTrainingButKeepHistory() {
        NetworkDocument doc = newDoc();
        NetworkDocument.Snapshot before = doc.snapshot();
        double w = doc.network().layer(0).weights()[0][0];
        TrainingRun r = run("run1", 1, doc.settings());
        doc.recordTrainingRun(r);
        doc.applyTrainedWeights(Network.create(STRUCTURE, 50), r.origin());
        doc.restore(before);
        assertThat(doc.status()).isEqualTo(TrainingStatus.UNTRAINED);
        assertThat(doc.weightsOrigin()).isNull();
        assertThat(doc.network().layer(0).weights()[0][0]).isEqualTo(w);
        assertThat(doc.history().trainingRuns()).hasSize(1);
    }

    @Test
    void historyFindsBestAndLatestTests() {
        NetworkDocument doc = newDoc();
        doc.recordTest(test(null, 0.90));
        doc.recordTest(test(null, 0.95));
        doc.recordTest(test(null, 0.93));
        assertThat(doc.history().bestTest().orElseThrow().accuracy()).isEqualTo(0.95);
        assertThat(doc.history().latestTest().orElseThrow().accuracy()).isEqualTo(0.93);
        assertThat(doc.history().tests().get(0).trialLabel()).isEqualTo("1");
    }

    @Test
    void listenersHearEveryChange() {
        NetworkDocument doc = newDoc();
        List<String> events = new ArrayList<>();
        doc.addListener(d -> events.add(d.name() + ":" + d.isDirty()));
        doc.markSaved();
        doc.rename("Renamed");
        doc.rename("Renamed");   // same name, no event
        assertThat(events).containsExactly("Test Net:false", "Renamed:true");
    }

    @Test
    void invalidSettingsAndNamesAreRejected() {
        NetworkDocument doc = newDoc();
        assertThatThrownBy(() -> doc.updateTrainingSettings(new TrainingSettings(101, 32, 0.1))).hasMessageContaining("Epochs");
        assertThatThrownBy(() -> doc.updateTrainingSettings(new TrainingSettings(5, 32, 1.5))).hasMessageContaining("Learning rate");
        assertThatThrownBy(() -> doc.rename("bad/name")).hasMessageContaining("'/'");
    }

    @Test
    void tracksWhichKindsOfChangeAreUnsaved() {
        NetworkDocument doc = newDoc();
        assertThat(doc.unsavedChanges()).containsExactly(UnsavedChange.NEW);
        doc.markSaved();
        assertThat(doc.unsavedChanges()).isEmpty();
        doc.recordTrainingRun(run("run1", 1, doc.settings()));
        doc.rename("Other");
        assertThat(doc.unsavedChanges()).containsExactlyInAnyOrder(UnsavedChange.TRAINING, UnsavedChange.RENAMED);
        doc.markSaved();
        assertThat(doc.unsavedChanges()).isEmpty();
        assertThat(doc.isDirty()).isFalse();
    }
}
