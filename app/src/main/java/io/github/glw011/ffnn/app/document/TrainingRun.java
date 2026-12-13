package io.github.glw011.ffnn.app.document;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

import io.github.glw011.ffnn.engine.train.TrainingSettings;

/**
 * One trial of an experiment run: training from fresh random weights.
 *
 * @param runId        id of the experiment run (shared by all its trials)
 * @param trial        1-based trial number within the run
 * @param trialsInRun  number of trials the run was started with
 * @param seed         seed used for initialization and shuffling
 * @param settings     training settings actually used
 * @param startedAt    when the trial started
 * @param trainSeconds time spent training
 * @param epochs       per-epoch metrics
 * @param outcome      how the trial ended
 */
public record TrainingRun(String runId, int trial, int trialsInRun, long seed, TrainingSettings settings,
                          Instant startedAt, double trainSeconds, List<EpochRecord> epochs, Outcome outcome) {

    public enum Outcome {
        /** Trained for every epoch. */
        COMPLETED,
        /** Stopped because training became unstable (NaN/Infinity). */
        UNSTABLE
    }

    public TrainingRun {
        Objects.requireNonNull(runId);
        Objects.requireNonNull(settings);
        Objects.requireNonNull(startedAt);
        Objects.requireNonNull(outcome);
        epochs = List.copyOf(epochs);
    }

    /** Identifies the weights this trial produced. */
    public WeightsOrigin origin() {
        return new WeightsOrigin(runId, trial);
    }
}
