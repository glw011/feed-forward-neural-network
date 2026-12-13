package io.github.glw011.ffnn.gui.digits;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.function.IntFunction;

import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.engine.eval.Misclassification;
import io.github.glw011.ffnn.engine.eval.TestResult;

/** The pictures a viewer can show for one test, and the filters of FR-72. */
public final class DigitEntries {
    /**
     * One picture.
     *
     * @param probabilities the network's output for each digit, or null when it wasn't saved
     */
    public record Entry(int index, int trueLabel, int guess, double[] probabilities) {
        public boolean correct() { return trueLabel == guess; }

        public double confidence() { return probabilities == null ? Double.NaN : probabilities[guess]; }
    }

    /** A filter; null digits mean "any". */
    public record Filter(Integer trueDigit, Integer guessedDigit, boolean showCorrect) {
        public static final Filter MISTAKES = new Filter(null, null, false);
    }

    private final List<Entry> mistakes;
    private final List<Integer> correctIndexes;
    private final Dataset data;
    private final IntFunction<double[]> outputs;

    /**
     * @param outputs the network's output for a test picture, used to show confidence for correct pictures
     *                (which tests don't save); null when the weights that took the test are gone
     */
    public DigitEntries(TestResult result, Dataset data, IntFunction<double[]> outputs) {
        this.data = data;
        this.outputs = outputs;
        mistakes = new ArrayList<>();
        BitSet wrong = new BitSet(data.size());
        for (Misclassification m : result.misclassifications()) {
            if (m.index() < 0 || m.index() >= data.size()) continue;
            mistakes.add(new Entry(m.index(), m.trueLabel(), m.predictedLabel(), m.probabilities()));
            wrong.set(m.index());
        }
        correctIndexes = new ArrayList<>();
        for (int i = 0; i < data.size(); i++) if (!wrong.get(i)) correctIndexes.add(i);
    }

    public int mistakeCount() { return mistakes.size(); }

    public int correctCount() { return correctIndexes.size(); }

    public boolean hasCorrectConfidence() { return outputs != null; }

    public List<Entry> filter(Filter f) {
        List<Entry> out = new ArrayList<>();
        if (!f.showCorrect()) {
            for (Entry e : mistakes) {
                if ((f.trueDigit() == null || e.trueLabel() == f.trueDigit())
                        && (f.guessedDigit() == null || e.guess() == f.guessedDigit())) out.add(e);
            }
            return out;
        }
        for (int i : correctIndexes) {
            int label = data.label(i);
            if ((f.trueDigit() == null || label == f.trueDigit())
                    && (f.guessedDigit() == null || label == f.guessedDigit())) out.add(new Entry(i, label, label, null));
        }
        return out;
    }

    /** The entry with its confidence filled in when it can be worked out. */
    public Entry withConfidence(Entry e) {
        if (e.probabilities() != null || outputs == null) return e;
        return new Entry(e.index(), e.trueLabel(), e.guess(), outputs.apply(e.index()));
    }
}
