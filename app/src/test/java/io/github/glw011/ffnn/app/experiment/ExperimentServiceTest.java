package io.github.glw011.ffnn.app.experiment;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.document.TrainingStatus;
import io.github.glw011.ffnn.engine.core.CancellationToken;
import io.github.glw011.ffnn.engine.eval.Evaluator;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.EpochMetrics;
import io.github.glw011.ffnn.engine.train.Samples;
import io.github.glw011.ffnn.engine.train.Trainer;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.engine.train.TrainingUnstableException;

class ExperimentServiceTest {
    static final NetworkStructure STRUCTURE = NetworkStructure.of(2, List.of(6), 2);
    static final TrainingSettings SETTINGS = new TrainingSettings(4, 8, 0.5);
    static final Samples TRAIN = points(200, 1);
    static final Samples TEST = points(100, 2);
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T15:04:05Z"), ZoneOffset.UTC);

    /** Points in the unit square; class 1 if above the diagonal. */
    static Samples points(int n, long seed) {
        SplittableRandom r = new SplittableRandom(seed);
        double[][] x = new double[n][];
        double[][] t = new double[n][];
        for (int i = 0; i < n; i++) {
            double a = r.nextDouble(), b = r.nextDouble();
            x[i] = new double[] {a, b};
            t[i] = b > a ? new double[] {0, 1} : new double[] {1, 0};
        }
        return Samples.of(x, t);
    }

    static ExperimentRequest request(int trials, Long seed) {
        return new ExperimentRequest(STRUCTURE, SETTINGS, trials, seed, TRAIN, TEST, "points-test", null);
    }

    static ExperimentService service(ExperimentService.TrainFunction f) {
        return new ExperimentService(CLOCK, () -> 777L, f);
    }

    static final ExperimentService.TrainFunction REAL = new Trainer()::train;

    static NetworkDocument doc() {
        return NetworkDocument.createNew("Points", STRUCTURE, SETTINGS, 1);
    }

    @Test
    void trialsUseConsecutiveSeedsAndRecordEverything() {
        List<Long> shuffleSeeds = new ArrayList<>();
        List<ExperimentEvent> events = new ArrayList<>();
        ExperimentResult r = service((n, s, set, seed, l, tok) -> {
            shuffleSeeds.add(seed);
            return REAL.train(n, s, set, seed, l, tok);
        }).run(request(3, 100L), events::add, CancellationToken.NONE);

        assertThat(r.cancelled()).isFalse();
        assertThat(r.runId()).isEqualTo("20261213-150405");
        assertThat(r.baseSeed()).isEqualTo(100);
        assertThat(r.trials()).extracting(t -> t.run().seed()).containsExactly(100L, 101L, 102L);
        assertThat(shuffleSeeds).containsExactly(100 ^ ExperimentService.SHUFFLE_SALT,
                101 ^ ExperimentService.SHUFFLE_SALT, 102 ^ ExperimentService.SHUFFLE_SALT);
        for (TrialResult t : r.trials()) {
            assertThat(t.completed()).isTrue();
            assertThat(t.run().trialsInRun()).isEqualTo(3);
            assertThat(t.run().settings()).isEqualTo(SETTINGS);
            assertThat(t.run().epochs()).hasSize(4).allSatisfy(e -> assertThat(e.testAccuracy()).isNotNull());
            assertThat(t.run().epochs().get(3).testAccuracy()).isEqualTo(t.accuracy());
            assertThat(t.test().trial()).isEqualTo(t.trial());
            assertThat(t.test().origin()).isEqualTo(t.run().origin());
            assertThat(t.test().datasetName()).isEqualTo("points-test");
            assertThat(t.accuracy()).isGreaterThan(0.6);
        }
        assertThat(events).filteredOn(e -> e instanceof ExperimentEvent.TrialFinished).hasSize(3);
        List<ExperimentEvent.Progress> progress = events.stream()
                .filter(e -> e instanceof ExperimentEvent.Progress).map(e -> (ExperimentEvent.Progress) e).toList();
        assertThat(progress).isNotEmpty();
        assertThat(progress).extracting(ExperimentEvent.Progress::overallFraction).isSorted();
        assertThat(progress.get(progress.size() - 1).overallFraction()).isEqualTo(1.0);
        assertThat(progress.get(progress.size() - 1).latestTestAccuracy()).isEqualTo(r.trials().get(2).accuracy());
    }

    @Test
    void sameSeedGivesSameResults() {
        ExperimentResult a = service(REAL).run(request(2, 5L), e -> {}, CancellationToken.NONE);
        ExperimentResult b = service(REAL).run(request(2, 5L), e -> {}, CancellationToken.NONE);
        assertThat(a.trials()).extracting(TrialResult::accuracy)
                .containsExactlyElementsOf(b.trials().stream().map(TrialResult::accuracy).toList());
    }

    @Test
    void randomSeedIsPickedAndRecordedWhenNoneGiven() {
        ExperimentResult r = service(REAL).run(request(2, null), e -> {}, CancellationToken.NONE);
        assertThat(r.baseSeed()).isEqualTo(777);
        assertThat(r.trials()).extracting(t -> t.run().seed()).containsExactly(777L, 778L);
    }

    @Test
    void networkKeepsBestTrialAndBecomesTrained() {
        NetworkDocument doc = doc();
        ExperimentResult r = service(REAL).run(request(4, 1L), e -> {}, CancellationToken.NONE);
        r.applyTo(doc);

        TrialResult kept = r.keptTrial().orElseThrow();
        assertThat(kept.accuracy()).isEqualTo(r.maxAccuracy().orElseThrow());
        assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED);
        assertThat(doc.weightsOrigin()).isEqualTo(kept.run().origin());
        assertThat(Evaluator.evaluate(doc.network(), TEST).accuracy()).isEqualTo(kept.accuracy());
        assertThat(doc.history().trainingRuns()).hasSize(4);
        assertThat(doc.history().tests()).hasSize(4);
        assertThat(r.averageAccuracy()).isPresent();
        assertThat(r.stdevAccuracy()).isPresent();
    }

    @Test
    void needsRetrainingBecomesTrainedAfterARun() {
        NetworkDocument doc = doc();
        service(REAL).run(request(1, 1L), e -> {}, CancellationToken.NONE).applyTo(doc);
        doc.updateTrainingSettings(new TrainingSettings(2, 8, 0.5));
        assertThat(doc.status()).isEqualTo(TrainingStatus.NEEDS_RETRAINING);
        ExperimentRequest req = ExperimentRequest.forDocument(doc, 1, 1L, TRAIN, TEST, "points-test");
        assertThat(req.settings()).isEqualTo(new TrainingSettings(2, 8, 0.5));
        ExperimentResult second = service(REAL).run(req, e -> {}, CancellationToken.NONE);
        assertThat(second.runId()).isEqualTo("20261213-150405-2");
        second.applyTo(doc);
        assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED);
        assertThat(doc.settingsOfCurrentWeights()).isEqualTo(new TrainingSettings(2, 8, 0.5));
    }

    @Test
    void unstableTrialIsRecordedAndRunContinues() {
        ExperimentService.TrainFunction blowsUpOnTrial2 = (n, s, set, seed, l, tok) -> {
            if (seed == (11 ^ ExperimentService.SHUFFLE_SALT)) {
                l.onEpochEnd(new EpochMetrics(1, 0.7, 0.5, 0.1));
                throw new TrainingUnstableException(2);
            }
            return REAL.train(n, s, set, seed, l, tok);
        };
        List<ExperimentEvent> events = new ArrayList<>();
        ExperimentResult r = service(blowsUpOnTrial2).run(request(3, 10L), events::add, CancellationToken.NONE);

        assertThat(r.trials()).hasSize(3);
        TrialResult bad = r.trials().get(1);
        assertThat(bad.completed()).isFalse();
        assertThat(bad.run().outcome()).isEqualTo(TrainingRun.Outcome.UNSTABLE);
        assertThat(bad.test()).isNull();
        assertThat(bad.run().epochs()).hasSize(1);
        assertThat(bad.unstableAtEpoch()).isEqualTo(2);
        assertThat(r.unstable()).containsExactly(bad);
        assertThat(r.completed()).extracting(TrialResult::trial).containsExactly(1, 3);
        assertThat(r.keptTrial().orElseThrow().trial()).isIn(1, 3);
        assertThat(r.averageAccuracy().orElseThrow())
                .isEqualTo((r.trials().get(0).accuracy() + r.trials().get(2).accuracy()) / 2);
        assertThat(events).filteredOn(e -> e instanceof ExperimentEvent.TrialFinished).hasSize(3);

        NetworkDocument doc = doc();
        r.applyTo(doc);
        assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED);
        assertThat(doc.history().trainingRuns()).extracting(TrainingRun::outcome)
                .containsExactly(TrainingRun.Outcome.COMPLETED, TrainingRun.Outcome.UNSTABLE, TrainingRun.Outcome.COMPLETED);
        assertThat(doc.history().tests()).hasSize(2);
    }

    @Test
    void allUnstableKeepsPreviousWeightsAndStatus() {
        NetworkDocument doc = doc();
        service(REAL).run(request(1, 1L), e -> {}, CancellationToken.NONE).applyTo(doc);
        double before = doc.network().layer(0).weights()[0][0];
        var origin = doc.weightsOrigin();

        ExperimentResult r = service((n, s, set, seed, l, tok) -> { throw new TrainingUnstableException(1); })
                .run(request(2, 50L), e -> {}, CancellationToken.NONE);
        assertThat(r.completed()).isEmpty();
        assertThat(r.keptTrial()).isEmpty();
        assertThat(r.averageAccuracy()).isEmpty();
        assertThat(r.best()).isNull();
        r.applyTo(doc);
        assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED);
        assertThat(doc.weightsOrigin()).isEqualTo(origin);
        assertThat(doc.network().layer(0).weights()[0][0]).isEqualTo(before);
        assertThat(doc.history().trainingRuns()).hasSize(3);
    }

    @Test
    void cancelKeepsWeightsAndStatusButRecordsFinishedTrials() {
        NetworkDocument doc = doc();
        double before = doc.network().layer(0).weights()[0][0];
        CancellationToken token = new CancellationToken();
        ExperimentService.TrainFunction cancelOnTrial2 = (n, s, set, seed, l, tok) -> {
            if (seed == (21 ^ ExperimentService.SHUFFLE_SALT)) token.cancel();
            return REAL.train(n, s, set, seed, l, tok);
        };
        ExperimentResult r = service(cancelOnTrial2).run(request(3, 20L), e -> {}, token);

        assertThat(r.cancelled()).isTrue();
        assertThat(r.trials()).extracting(TrialResult::trial).containsExactly(1);
        r.applyTo(doc);
        assertThat(doc.status()).isEqualTo(TrainingStatus.UNTRAINED);
        assertThat(doc.weightsOrigin()).isNull();
        assertThat(doc.network().layer(0).weights()[0][0]).isEqualTo(before);
        assertThat(doc.history().trainingRuns()).hasSize(1);
        assertThat(doc.history().tests()).hasSize(1);
        assertThat(doc.currentScore()).isEmpty(); // untrained: the cancelled trial's test isn't "its" score
    }

    @Test
    void currentScoreIsTheKeptTrialsTestEvenAfterACancelledRun() {
        NetworkDocument doc = doc();
        ExperimentResult first = service(REAL).run(request(2, 1L), e -> {}, CancellationToken.NONE);
        first.applyTo(doc);
        double kept = first.keptTrial().orElseThrow().accuracy();
        assertThat(doc.currentScore().orElseThrow().accuracy()).isEqualTo(kept);

        CancellationToken token = new CancellationToken();
        ExperimentService.TrainFunction cancelOnTrial2 = (n, s, set, seed, l, tok) -> {
            if (seed == (31 ^ ExperimentService.SHUFFLE_SALT)) token.cancel();
            return REAL.train(n, s, set, seed, l, tok);
        };
        ExperimentRequest req = ExperimentRequest.forDocument(doc, 2, 30L, TRAIN, TEST, "points-test");
        service(cancelOnTrial2).run(req, e -> {}, token).applyTo(doc);
        assertThat(doc.history().tests()).hasSize(3);
        assertThat(doc.currentScore().orElseThrow().accuracy()).isEqualTo(kept);
    }

    @Test
    void tiesKeepTheEarliestTrialAndStdevNeedsTwo() {
        TrialResult t1 = trial(1, 0.9), t2 = trial(2, 0.95), t3 = trial(3, 0.95);
        ExperimentResult r = new ExperimentResult("r", 1, 3, List.of(t1, t2, t3), false, null);
        assertThat(r.keptTrial().orElseThrow().trial()).isEqualTo(2);
        assertThat(r.stdevAccuracy().orElseThrow()).isCloseTo(0.028867513, org.assertj.core.data.Offset.offset(1e-6));
        assertThat(new ExperimentResult("r", 1, 1, List.of(t1), false, null).stdevAccuracy()).isEmpty();
    }

    static TrialResult trial(int k, double accuracy) {
        TrainingRun run = new TrainingRun("r", k, 3, k, SETTINGS, Instant.EPOCH, 1, List.of(), TrainingRun.Outcome.COMPLETED);
        int correct = (int) Math.round(accuracy * 100);
        List<io.github.glw011.ffnn.engine.eval.Misclassification> wrong = new ArrayList<>();
        for (int i = correct; i < 100; i++) wrong.add(new io.github.glw011.ffnn.engine.eval.Misclassification(i, 0, 1, new double[] {0.4, 0.6}));
        TestResult res = new TestResult(100, new int[] {100, 0}, new int[] {correct, 0},
                new int[][] {{correct, 100 - correct}, {0, 0}}, wrong);
        return new TrialResult(run, new TestRecord(Instant.EPOCH, "t", run.origin(), k, SETTINGS, res));
    }

    @Test
    void everyTrialFinishedEventSurvivesAThrottledRunner() throws Exception {
        List<ExperimentEvent> events = new java.util.concurrent.CopyOnWriteArrayList<>();
        java.util.concurrent.CompletableFuture<ExperimentResult> done = new java.util.concurrent.CompletableFuture<>();
        try (var runner = new io.github.glw011.ffnn.app.task.TaskRunner(Runnable::run, 10_000)) {
            runner.submit(service(REAL).task(request(3, 1L)), new io.github.glw011.ffnn.app.task.TaskListener<>() {
                @Override public void onProgress(ExperimentEvent e) { events.add(e); }
                @Override public void onSuccess(ExperimentResult r) { done.complete(r); }
                @Override public void onFailure(Throwable t) { done.completeExceptionally(t); }
            });
            assertThat(done.get(30, java.util.concurrent.TimeUnit.SECONDS).trials()).hasSize(3);
        }
        assertThat(events).filteredOn(e -> e instanceof ExperimentEvent.TrialFinished)
                .extracting(e -> ((ExperimentEvent.TrialFinished) e).result().trial()).containsExactly(1, 2, 3);
    }

    @Test
    void testServiceRecordsTrialDash() throws Exception {
        NetworkDocument doc = doc();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> TestService.request(doc, TEST, "points-test"))
                .isInstanceOf(IllegalStateException.class);
        service(REAL).run(request(1, 1L), e -> {}, CancellationToken.NONE).applyTo(doc);

        List<TestService.Progress> progress = new ArrayList<>();
        TestRecord rec = new TestService(CLOCK).task(TestService.request(doc, TEST, "points-test"))
                .run(new io.github.glw011.ffnn.app.task.TaskContext<>() {
                    public CancellationToken token() { return CancellationToken.NONE; }
                    public void progress(TestService.Progress p) { progress.add(p); }
                    public void event(TestService.Progress p) { progress.add(p); }
                });
        assertThat(rec.trial()).isNull();
        assertThat(rec.trialLabel()).isEqualTo("-");
        assertThat(rec.origin()).isEqualTo(doc.weightsOrigin());
        assertThat(rec.settingsUsed()).isEqualTo(SETTINGS);
        assertThat(rec.accuracy()).isEqualTo(doc.history().tests().get(0).accuracy());
        assertThat(progress).isNotEmpty();
        assertThat(progress.get(progress.size() - 1).done()).isEqualTo(TEST.size());
        assertThat(SettingsLimits.MAX_TRIALS).isEqualTo(10);
    }

    @Test
    void datasetsAreFittedToTheNetworkOrRefusedWithAReason() throws Exception {
        io.github.glw011.ffnn.data.RawData raw = new io.github.glw011.ffnn.data.RawData(
                new byte[][] {{1, 2}, {3, 4}}, new int[] {0, 1}, null, null);
        io.github.glw011.ffnn.data.Dataset two = io.github.glw011.ffnn.data.Dataset.create("Two", io.github.glw011.ffnn.data.DatasetRole.TEST,
                "", raw, null, null);
        assertThat(ExperimentService.fitted(two, NetworkStructure.of(2, List.of(), 3)).classCount()).isEqualTo(3);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> ExperimentService.fitted(two, NetworkStructure.of(5, List.of(), 3)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("\"Two\"").hasMessageContaining("2 numbers");
    }
}
