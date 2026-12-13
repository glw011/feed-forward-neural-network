package io.github.glw011.ffnn.app.document;

import java.time.Instant;
import java.util.Objects;

import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

/**
 * One test of the network on a test dataset (FR-52).
 *
 * @param timestamp    when the test ran
 * @param datasetName  test dataset used
 * @param origin       the trial whose weights were tested, or null for imported weights
 * @param trial        trial number if the test was part of an experiment run, or null for a test on its own ("-")
 * @param settingsUsed training settings that produced the tested weights, or null for imported weights
 * @param result       the detailed result, including every misclassification
 */
public record TestRecord(Instant timestamp, String datasetName, WeightsOrigin origin, Integer trial,
                         TrainingSettings settingsUsed, TestResult result) {

    public TestRecord {
        Objects.requireNonNull(timestamp);
        Objects.requireNonNull(datasetName);
        Objects.requireNonNull(result);
    }

    /** Trial label for display and CSV: the trial number, or "-" for a test on its own. */
    public String trialLabel() {
        return trial == null ? "-" : String.valueOf(trial);
    }

    public double accuracy() {
        return result.accuracy();
    }
}
