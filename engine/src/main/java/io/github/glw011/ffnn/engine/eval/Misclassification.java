package io.github.glw011.ffnn.engine.eval;

/**
 * One test sample the network got wrong.
 *
 * @param index          position of the sample in the test dataset (used to find its image)
 * @param trueLabel      the correct class
 * @param predictedLabel the network's guess
 * @param probabilities  the network's output for every class
 */
public record Misclassification(int index, int trueLabel, int predictedLabel, double[] probabilities) {

    /** How sure the network was of its (wrong) guess. */
    public double confidence() {
        return probabilities[predictedLabel];
    }
}
