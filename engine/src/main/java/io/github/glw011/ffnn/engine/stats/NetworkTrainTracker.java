package io.github.glw011.ffnn.engine.stats;

import java.util.ArrayList;

public class NetworkTrainTracker extends NetworkTracker {
    int epoch;
    int[][] epochsActualCorrect;
    int[][] epochsExpectedCorrect;

    public NetworkTrainTracker(int outputSize, int epochs) {
        super(outputSize);
        
        this.epoch = 0;
        this.epochsActualCorrect = new int[epochs][outputSize];
        this.epochsExpectedCorrect = new int[epochs][outputSize];

        this.misclassCases = new ArrayList<>();
    }

    @Override 
    protected void countMiss(int caseId, int expectedIdx, int actualIdx, double[] activations) {
        super.countMiss(caseId, expectedIdx, actualIdx, activations);
        this.epochsExpectedCorrect[this.epoch][expectedIdx] += 1;
    }
    
    @Override
    protected void countCorrect(int correctIdx) {
        super.countCorrect(correctIdx);
        this.epochsExpectedCorrect[this.epoch][correctIdx] += 1;
        this.epochsActualCorrect[this.epoch][correctIdx] += 1;
    }


    @Override 
    public void clear() {
        super.clear();
        for(int i=0; i < epochsActualCorrect.length; i++)
            super.clearCountsArray(epochsActualCorrect[i]);
        for(int i=0; i < epochsExpectedCorrect.length; i++)
            super.clearCountsArray(epochsExpectedCorrect[i]);
    }

    public void endCurrEpoch() {this.epoch++;}

    public int[][] epochsActualCorrect() {return this.epochsActualCorrect;}

    public int[][] epochsExpectedCorrect() {return this.epochsExpectedCorrect;}
}
