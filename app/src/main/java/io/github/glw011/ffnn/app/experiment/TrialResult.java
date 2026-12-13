package io.github.glw011.ffnn.app.experiment;

import java.util.Objects;

import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;

/**
 * One finished trial.
 *
 * @param run  the training record (outcome COMPLETED or UNSTABLE)
 * @param test the final test, or null if the trial was unstable
 */
public record TrialResult(TrainingRun run, TestRecord test) {
    public TrialResult {
        Objects.requireNonNull(run);
        if ((run.outcome() == TrainingRun.Outcome.COMPLETED) != (test != null)) {
            throw new IllegalArgumentException("A completed trial has a test; an unstable one doesn't");
        }
    }

    public boolean completed() {
        return run.outcome() == TrainingRun.Outcome.COMPLETED;
    }

    public int trial() {
        return run.trial();
    }

    /** Final test accuracy (0-1). Only for completed trials. */
    public double accuracy() {
        if (test == null) throw new IllegalStateException("Trial " + trial() + " was unstable");
        return test.accuracy();
    }

    /** Epoch at which an unstable trial broke down (one after its last finished epoch). */
    public int unstableAtEpoch() {
        return run.epochs().size() + 1;
    }
}
