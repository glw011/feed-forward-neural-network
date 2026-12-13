package io.github.glw011.ffnn.gui.hub;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.experiment.ExperimentResult;
import io.github.glw011.ffnn.app.experiment.TrialResult;
import io.github.glw011.ffnn.engine.eval.Misclassification;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.gui.support.Messages;

class TrainTabTest {
    static final NetworkStructure S = NetworkStructure.of(4, List.of(3), 2);
    final Messages m = Messages.load(AppConfig.get());

    @Test
    void retrainQuestionOnlyWhenSomethingWouldBeLost() {
        NetworkDocument doc = NetworkDocument.createNew("N", S, SettingsLimits.DEFAULT_TRAINING, 1);
        assertThat(TrainTab.needsRetrainQuestion(doc)).isFalse(); // untrained: nothing to lose, even unsaved
        doc.markSaved();
        assertThat(TrainTab.needsRetrainQuestion(doc)).isFalse(); // untrained and saved
        TrainingRun run = run(1, TrainingRun.Outcome.COMPLETED);
        doc.recordTrainingRun(run);
        doc.applyTrainedWeights(Network.create(S, 1), run.origin());
        doc.markSaved();
        assertThat(TrainTab.needsRetrainQuestion(doc)).isTrue(); // trained
        doc.updateTrainingSettings(new TrainingSettings(9, 32, 0.1));
        assertThat(TrainTab.needsRetrainQuestion(doc)).isFalse(); // already agreed (FR-48a)
    }

    @Test
    void summaryNamesKeptTrialStatsAndUnstableTrials() {
        ExperimentResult r = new ExperimentResult("r", 5, 3,
                List.of(trial(1, 90), new TrialResult(run(2, TrainingRun.Outcome.UNSTABLE), null), trial(3, 95)), false, null);
        String html = TrainSummary.html(m, r).replaceAll("<[^>]+>", " ");
        assertThat(html).contains("Training done! Your network got 95").contains("Unstable (epoch 1)")
                .contains("kept trial 3").contains("1 trial(s) became unstable").contains("Average: 92");
    }

    @Test
    void summaryWhenEveryTrialIsUnstable() {
        ExperimentResult r = new ExperimentResult("r", 5, 1, List.of(new TrialResult(run(1, TrainingRun.Outcome.UNSTABLE), null)), false, null);
        assertThat(TrainSummary.html(m, r)).contains("Every trial became unstable").contains("too big");
    }

    @Test
    void summaryWhenCancelled() {
        ExperimentResult r = new ExperimentResult("r", 5, 3, List.of(trial(1, 90)), true, null);
        assertThat(TrainSummary.html(m, r)).contains("stopped after 1").contains("went back").doesNotContain("★");
    }

    static TrainingRun run(int k, TrainingRun.Outcome outcome) {
        return new TrainingRun("r", k, 3, 4 + k, SettingsLimits.DEFAULT_TRAINING, Instant.EPOCH, 1, List.of(), outcome);
    }

    static TrialResult trial(int k, int correct) {
        List<Misclassification> wrong = new ArrayList<>();
        for (int i = correct; i < 100; i++) wrong.add(new Misclassification(i, 0, 1, new double[] {0.4, 0.6}));
        TestResult res = new TestResult(100, new int[] {100, 0}, new int[] {correct, 0}, new int[][] {{correct, 100 - correct}, {0, 0}}, wrong);
        TrainingRun run = run(k, TrainingRun.Outcome.COMPLETED);
        return new TrialResult(run, new TestRecord(Instant.EPOCH, "t", run.origin(), k, SettingsLimits.DEFAULT_TRAINING, res));
    }
}
