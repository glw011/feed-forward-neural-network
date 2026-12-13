package io.github.glw011.ffnn.engine.config;

public class TrainingConfig {
    boolean debug;               // prints additional network info for debugging
    boolean trackEpochs;         // track the accuracy stats for each training epoch
    boolean showDistributions;   // show distribution of output activations

    //int outputSize;              // number of nodes in output layer
    int batchSize;               // batch size used for network training
    int epochs;                  // number of training epochs to perform          
    double learnRate;            // learning rate 'eta'

    public TrainingConfig(int batchSize, int epochs, double learnRate) {
        this.debug = false;
        this.trackEpochs = false;
        this.showDistributions = false;
        //this.outputSize = outputSize;

        this.setBatchSize(batchSize);
        this.setEpochs(epochs);
        this.setLearnRate(learnRate);
    }

    public TrainingConfig(TrainingConfig other) {
        this.debug = other.debug();
        this.trackEpochs = other.trackEpochs();
        this.showDistributions = other.showDistributions();
        //this.outputSize = other.outputSize();

        this.setBatchSize(other.batchSize());
        this.setEpochs(other.epochs());
        this.setLearnRate(other.learnRate());
    }

    public static TrainingConfig defaultConfig() {
        return new TrainingConfig(10, 10, 0.15f);
    }

    public void debugOn() {this.debug = true;}
    public void debugOff() {this.debug = false;}

    public boolean debug() {return this.debug;}

    public void epochTrackingOn() {this.trackEpochs = true;}
    public void epochTrackingOff() {this.trackEpochs = false;}

    public void distributionsOn() {this.showDistributions = true;}
    public void distributionsOff() {this.showDistributions = false;}

    public void setBatchSize(int batchSize) {this.batchSize = (batchSize > 0) ? batchSize : 10;}
    public void setEpochs(int epochs) {this.epochs = (epochs > 0) ? epochs : 10;}
    public void setLearnRate(double learnRate) {
        this.learnRate = (learnRate > 0 && learnRate < 1) ? learnRate : 0.15f;
    }

    public boolean trackEpochs() {return this.trackEpochs;}
    public boolean showDistributions() {return this.showDistributions;}

    public int batchSize() {return this.batchSize;}
    public int epochs() {return this.epochs;}
    public double learnRate() {return this.learnRate;}

    //public int outputSize() {return this.outputSize;}
}
