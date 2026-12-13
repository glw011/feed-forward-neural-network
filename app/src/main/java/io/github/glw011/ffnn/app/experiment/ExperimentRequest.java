package io.github.glw011.ffnn.app.experiment;

import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TrainingRun;

import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.Samples;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

/**
 * Everything an experiment run needs. Built on the UI thread from the network document, so the
 * background thread never reads the document.
 *
 * @param structure       network shape
 * @param settings        training settings to use
 * @param trials          number of trials (1-10)
 * @param seed            base seed, or null to pick a random one (trial k uses seed + k - 1)
 * @param training        training samples
 * @param test            test samples (tested after every epoch)
 * @param testDatasetName name of the test dataset, for history and the results log
 * @param usedRunIds      run ids already in the network's history, so the new id is unique
 */
public record ExperimentRequest(NetworkStructure structure, TrainingSettings settings, int trials, Long seed,
                                Samples training, Samples test, String testDatasetName, Set<String> usedRunIds) {

    /** A request for {@code doc} using its structure and current settings. Call on the UI thread. */
    public static ExperimentRequest forDocument(NetworkDocument doc, int trials, Long seed, Samples training,
                                                Samples test, String testDatasetName) {
        Set<String> used = doc.history().trainingRuns().stream().map(TrainingRun::runId).collect(Collectors.toSet());
        return new ExperimentRequest(doc.structure(), doc.settings(), trials, seed, training, test, testDatasetName, used);
    }

    public ExperimentRequest {
        usedRunIds = usedRunIds == null ? Set.of() : Set.copyOf(usedRunIds);
        Objects.requireNonNull(structure);
        Objects.requireNonNull(settings);
        Objects.requireNonNull(training);
        Objects.requireNonNull(test);
        Objects.requireNonNull(testDatasetName);
        if (trials < SettingsLimits.MIN_TRIALS || trials > SettingsLimits.MAX_TRIALS) {
            throw new IllegalArgumentException("Trials must be " + SettingsLimits.MIN_TRIALS + "-" + SettingsLimits.MAX_TRIALS);
        }
    }
}
