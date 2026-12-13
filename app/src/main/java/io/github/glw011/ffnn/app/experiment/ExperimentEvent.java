package io.github.glw011.ffnn.app.experiment;

/** Events sent while an experiment runs. */
public sealed interface ExperimentEvent {

    /**
     * Where the run is up to (FR-42).
     *
     * @param trial              current trial (1-based)
     * @param trials             trials in the run
     * @param epoch              current epoch (1-based)
     * @param epochs             epochs per trial
     * @param epochFraction      how much of the current epoch's training is done (0-1)
     * @param elapsedSeconds     time since the run started
     * @param etaSeconds         estimated time remaining, or null while too early to tell
     * @param latestTestAccuracy test accuracy after the latest finished epoch (0-1), or null
     */
    record Progress(int trial, int trials, int epoch, int epochs, double epochFraction, double elapsedSeconds,
                    Double etaSeconds, Double latestTestAccuracy) implements ExperimentEvent {

        /** Fraction of the whole run that is done (0-1). */
        public double overallFraction() {
            return ((trial - 1) + ((epoch - 1) + epochFraction) / epochs) / trials;
        }
    }

    /** A trial finished (completed or unstable). Sent before the next trial starts. */
    record TrialFinished(TrialResult result) implements ExperimentEvent {}
}
