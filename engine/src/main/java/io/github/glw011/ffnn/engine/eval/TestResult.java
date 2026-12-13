package io.github.glw011.ffnn.engine.eval;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Results of classifying every sample in a test set. Correctly classified samples are not stored:
 * they are the complement of {@link #misclassifications()} (see {@link #correctIndices()}).
 *
 * @param total             samples tested
 * @param perClassTotal     samples whose true class is {@code k}
 * @param perClassCorrect   samples of class {@code k} classified correctly
 * @param confusion         {@code confusion[true][predicted]} counts
 * @param misclassifications every wrong answer, in dataset order
 */
public record TestResult(int total, int[] perClassTotal, int[] perClassCorrect, int[][] confusion,
                         List<Misclassification> misclassifications) {

    public TestResult {
        misclassifications = List.copyOf(misclassifications);
    }

    public int classCount() {
        return perClassTotal.length;
    }

    public int correct() {
        return total - misclassifications.size();
    }

    public int incorrect() {
        return misclassifications.size();
    }

    /** Fraction (0-1) classified correctly. */
    public double accuracy() {
        return total == 0 ? 0.0 : (double) correct() / total;
    }

    /** Fraction (0-1) of class {@code k} classified correctly, or NaN if the test set had none. */
    public double classAccuracy(int k) {
        return perClassTotal[k] == 0 ? Double.NaN : (double) perClassCorrect[k] / perClassTotal[k];
    }

    /** Indices of correctly classified samples: every index not in {@link #misclassifications()}. */
    public List<Integer> correctIndices() {
        Set<Integer> wrong = new HashSet<>();
        for (Misclassification m : misclassifications) wrong.add(m.index());
        List<Integer> correct = new ArrayList<>(correct());
        for (int i = 0; i < total; i++) if (!wrong.contains(i)) correct.add(i);
        return correct;
    }
}
