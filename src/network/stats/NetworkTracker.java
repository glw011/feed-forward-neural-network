package src.network.stats;

import java.util.ArrayList;
import java.util.List;


public class NetworkTracker {
    int[] totalActualCorrect;
    int[] totalExpectedCorrect;

    List<Misclassification> misclassCases;

    public NetworkTracker(int outputSize) {
        this.totalActualCorrect = new int[outputSize];
        this.totalExpectedCorrect = new int[outputSize];
        this.misclassCases = new ArrayList<>();
    }

    public void countMiss(int expectedIdx, int actualIdx, double[] activations, int caseIdx) {
        this.totalExpectedCorrect[expectedIdx] += 1;
        this.misclassCases.add(new Misclassification(caseIdx, activations.clone()));
    }

    public void countCorrect(int correctIdx) {
        this.totalExpectedCorrect[correctIdx] += 1;
        this.totalActualCorrect[correctIdx] += 1;
    }

    public void clear() {
        clearCountsArray(this.totalActualCorrect);
        clearCountsArray(this.totalExpectedCorrect);
        this.misclassCases.clear();
    }

    protected static void clearCountsArray(int[] counts) {
        for(int i=0; i<counts.length; i++) counts[i] = 0;
    }

    public int[] totalActualCorrect() {return this.totalActualCorrect;}

    public int[] totalExpectedCorrect() {return this.totalExpectedCorrect;}
}
