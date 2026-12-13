package io.github.glw011.ffnn.engine.eval;

import java.util.ArrayList;
import java.util.List;

import io.github.glw011.ffnn.engine.core.CancellationToken;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.Prediction;
import io.github.glw011.ffnn.engine.train.Samples;

/** Measures how well a network classifies a set of labelled samples. Does not change the network. */
public final class Evaluator {

    /** Receives progress during an evaluation. */
    @FunctionalInterface
    public interface ProgressListener {
        ProgressListener NONE = (done, total) -> {};

        void onProgress(int done, int total);
    }

    private static final int PROGRESS_INTERVAL = 250;

    private Evaluator() {}

    public static TestResult evaluate(Network network, Samples samples) {
        return evaluate(network, samples, ProgressListener.NONE, CancellationToken.NONE);
    }

    /**
     * Classifies every sample.
     *
     * @throws io.github.glw011.ffnn.engine.core.CancelledException if {@code token} is cancelled
     */
    public static TestResult evaluate(Network network, Samples samples, ProgressListener listener,
                                      CancellationToken token) {
        int classes = network.structure().outputSize();
        if (samples.classCount() != classes || samples.inputSize() != network.structure().inputSize()) {
            throw new IllegalArgumentException("Samples don't match network " + network.structure().describe());
        }
        int n = samples.size();
        int[] perClassTotal = new int[classes];
        int[] perClassCorrect = new int[classes];
        int[][] confusion = new int[classes][classes];
        List<Misclassification> wrong = new ArrayList<>();
        double[] input = new double[samples.inputSize()];

        for (int i = 0; i < n; i++) {
            if (i % PROGRESS_INTERVAL == 0) {
                token.throwIfCancelled();
                listener.onProgress(i, n);
            }
            samples.copyInput(i, input);
            double[] output = network.forward(input);
            int predicted = Prediction.argmax(output);
            int actual = samples.label(i);
            perClassTotal[actual]++;
            confusion[actual][predicted]++;
            if (predicted == actual) {
                perClassCorrect[actual]++;
            } else {
                wrong.add(new Misclassification(i, actual, predicted, output.clone()));
            }
        }
        listener.onProgress(n, n);
        return new TestResult(n, perClassTotal, perClassCorrect, confusion, wrong);
    }
}
