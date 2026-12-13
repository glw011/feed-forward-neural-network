package io.github.glw011.ffnn.engine.config;

public class NetworkConfig {
    boolean debug;               // prints additional network info during training/tests for debugging
    //boolean trackTrainOutput;    // track the accuracy stats of individual digits
    //boolean showDistributions;   // show distribution for output when running network on testing data

    int inputSize;               // number of nodes in input layer
    int[] hiddenLayerSizes;      // array containing size of each hidden layer
    int outputSize;              // number of nodes in output layer

    //int batchSize;               // batch size used for network training
    //int epochs;                  // number of training epochs to perform          
    //double learnRate;            // learning rate 'eta'
    
    NetworkConfig() {
        this.debug = false;
        //this.trackTrainOutput = true;
        //this.showDistributions = true;

        this.inputSize = 784;
        this.outputSize = 10;
        int[] hidden = {256, 128, 64, 32};
        this.hiddenLayerSizes = hidden;

        //this.batchSize = 10;
        //this.epochs = 10;
        //this.learnRate = 0.15f;
    }

    public NetworkConfig(int inputSize, int outputSize, int[] hiddenLayerSizes) {
        this.debug = false;
        this.inputSize = inputSize;
        this.outputSize = outputSize;
        this.hiddenLayerSizes = hiddenLayerSizes;
    }

    public NetworkConfig(NetworkConfig other) {
        this.debug = other.debug;
        this.inputSize = other.inputSize;
        this.outputSize = other.outputSize;
        this.hiddenLayerSizes = other.hiddenLayerSizes;
    }

    public static NetworkConfig defaultMnistConfig() {return new NetworkConfig();}

    public void debugOn() {this.debug = true;}
    public void debugOff() {this.debug = false;}

    public boolean debug() {return this.debug;}

    public int inputSize() {return this.inputSize;}
    public int outputSize() {return this.outputSize;}
    public int[] hiddenLayerSizes() {return this.hiddenLayerSizes;}
    public int totalHiddenLayers() {return this.hiddenLayerSizes.length;}
    public int totalLayers() {return this.hiddenLayerSizes.length+1;}
}
