package io.github.glw011.ffnn.app.experiment;

import java.util.List;
import java.util.Optional;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.engine.model.Network;

/**
 * The outcome of an experiment run (FR-44). Statistics use completed trials only; unstable
 * trials are listed but don't count toward the average, min, max, or the kept trial.
 *
 * @param runId       id shared by every trial of the run
 * @param baseSeed    seed of trial 1
 * @param trialsAsked trials the run was started with
 * @param trials      trials that finished, in order
 * @param cancelled   true if the student cancelled before all trials finished
 * @param best        weights of the best completed trial, or null if none completed
 */
public record ExperimentResult(String runId, long baseSeed, int trialsAsked, List<TrialResult> trials,
                               boolean cancelled, Network best) {

    public ExperimentResult {
        trials = List.copyOf(trials);
    }

    public List<TrialResult> completed() {
        return trials.stream().filter(TrialResult::completed).toList();
    }

    public List<TrialResult> unstable() {
        return trials.stream().filter(t -> !t.completed()).toList();
    }

    /** The trial whose weights the network keeps: highest accuracy, earliest on a tie. */
    public Optional<TrialResult> keptTrial() {
        TrialResult best = null;
        for (TrialResult t : completed()) {
            if (best == null || t.accuracy() > best.accuracy()) best = t;
        }
        return Optional.ofNullable(best);
    }

    public Optional<Double> averageAccuracy() {
        return completed().stream().mapToDouble(TrialResult::accuracy).average().stream().boxed().findFirst();
    }

    public Optional<Double> minAccuracy() {
        return completed().stream().map(TrialResult::accuracy).min(Double::compare);
    }

    public Optional<Double> maxAccuracy() {
        return completed().stream().map(TrialResult::accuracy).max(Double::compare);
    }

    /** Sample standard deviation of completed trials' accuracy; empty with fewer than 2. */
    public Optional<Double> stdevAccuracy() {
        List<TrialResult> c = completed();
        if (c.size() < 2) return Optional.empty();
        double mean = averageAccuracy().orElseThrow();
        double ss = 0;
        for (TrialResult t : c) ss += (t.accuracy() - mean) * (t.accuracy() - mean);
        return Optional.of(Math.sqrt(ss / (c.size() - 1)));
    }

    /** Average training time of completed trials, in seconds (unstable trials stop early, so they'd skew it). */
    public Optional<Double> averageTrainSeconds() {
        return completed().stream().mapToDouble(t -> t.run().trainSeconds()).average().stream().boxed().findFirst();
    }

    /**
     * Records the run in the document's history and, if the run finished with at least one completed
     * trial, gives the network the best trial's weights (status TRAINED). A cancelled run or one where
     * every trial was unstable leaves the weights and status as they were (FR-43, FR-44). Call on the
     * UI thread.
     */
    public void applyTo(NetworkDocument doc) {
        for (TrialResult t : trials) {
            doc.recordTrainingRun(t.run());
            if (t.test() != null) doc.recordTest(t.test());
        }
        if (!cancelled && best != null) {
            doc.applyTrainedWeights(best, keptTrial().orElseThrow().run().origin());
        }
    }
}
