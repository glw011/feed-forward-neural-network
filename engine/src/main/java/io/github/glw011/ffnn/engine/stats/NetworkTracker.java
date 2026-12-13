package io.github.glw011.ffnn.engine.stats;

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

    protected void countMiss(int caseId, int expectedIdx, int actualIdx, double[] activations) {
        this.totalExpectedCorrect[expectedIdx] += 1;
        this.misclassCases.add(new Misclassification(caseId, activations.clone()));
    }

    protected void countCorrect(int correctIdx) {
        this.totalExpectedCorrect[correctIdx] += 1;
        this.totalActualCorrect[correctIdx] += 1;
    }

    public void trackOutput(int caseId, int expectedIdx, int actualIdx, double[] activsOut) {
        if(actualIdx == expectedIdx) {
            this.countCorrect(expectedIdx);
        } else {
            this.countMiss(caseId, expectedIdx, actualIdx, activsOut);
        }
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
