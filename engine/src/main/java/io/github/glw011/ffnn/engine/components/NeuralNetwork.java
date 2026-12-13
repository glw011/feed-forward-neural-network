package src.network.components;

import java.util.Random;

import src.network.components.activations.ActivFunType;
import src.network.config.NetworkConfig;
import src.network.data.DataSet;
import src.network.persist.LayersSnapshot;
import src.network.persist.NetworkSnapshot;
import src.network.training.Gradients;
import src.network.training.LayerGrads;

public class NeuralNetwork {
    String name;
    NetworkConfig config;
    boolean isTrained;

    Layer[] hiddenLayers;
    Layer outputLayer;

    NeuralNetwork() {}

    public NeuralNetwork(String name, NetworkConfig config) {
        this.name = name;
        this.config = config;

        this.hiddenLayers = new Layer[config.hiddenLayerSizes().length];
        int prevLayerSize = config.inputSize();
        
        for(int i=0; i < config.hiddenLayerSizes().length; i++) {
            this.hiddenLayers[i] = new Layer(config.hiddenLayerSizes()[i], prevLayerSize, ActivFunType.RELU);
            prevLayerSize = config.hiddenLayerSizes()[i];
        }

        this.outputLayer = new Layer(config.outputSize(), prevLayerSize, ActivFunType.SIGMOID);
        this.isTrained = false;
    }

    public static double[] feedForward(NeuralNetwork network, double[] input) {
        double[] prevActivs = input;
        for(int i=0; i < network.hiddenLayers.length; i++) {
            prevActivs = network.hiddenLayers[i].computeActivations(prevActivs);
        }

        return network.outputLayer.computeActivations(prevActivs);
    }

    public static double[][] batchFeedForward(NeuralNetwork network, double[][] batchInputs) {
        double[] prevActivs;
        double[][] batchOuts = new double[batchInputs.length][network.outputSize()];
        for(int i = 0; i < batchInputs.length; i++) {
            prevActivs = batchInputs[i];
            for(int j=0; j < network.hiddenLayers.length; j++) {
                prevActivs = network.hiddenLayers[j].computeActivations(prevActivs);
            }
            batchOuts[i] = network.outputLayer.computeActivations(prevActivs);            
        }

        return batchOuts;
    }

    public static void backPropagate(NeuralNetwork network, double[] input, double[] target, Gradients grads) {
        for(int i=0; i < network.outputLayer.size(); i++) {
            grads.toOutLayer().errors()[i] = network.lossDerivative(network.outputLayer.activations()[i], target[i]) 
                                                    * network.outputLayer.activationDerivativeVal(network.outputLayer.activations[i]);
            grads.toOutLayer().bias()[i] += grads.toOutLayer().errors()[i];
        }

        double errSum;
        Layer outLayer = network.outputLayer;
        LayerGrads lossGrads = grads.toOutLayer();
        for(int i=network.hiddenLayers.length-1; i >= 0; i--) {

            for(int j=0; j < network.hiddenLayers[i].size(); j++) {
                errSum = 0.f;

                for(int k=0; k < outLayer.size(); k++) {
                    lossGrads.weights()[k][j] += network.hiddenLayers[i].activations()[j] * lossGrads.errors()[k];
                    errSum += outLayer.weights()[k][j] * lossGrads.errors()[k];
                }

                grads.toHidLayer()[i].errors()[j] = errSum * network.hiddenLayers[i].activationDerivativeVal(network.hiddenLayers[i].activations()[j]);
                grads.toHidLayer()[i].bias()[j] += grads.toHidLayer()[i].errors()[j];
            }
            lossGrads = grads.toHidLayer()[i];
            outLayer = network.hiddenLayers[i];
        }


        for(int j=0; j < input.length; j++) {
            for(int k=0; k < outLayer.size(); k++) {
                lossGrads.weights()[k][j] += input[j] * lossGrads.errors()[k];
            }
        }
    }

    /* TODO change to enum + lambda (matching activ fun) so that changing the loss function also updates this logic to use its derivative */
    private double lossDerivative(double activationVal, double targetVal) {
        return activationVal - targetVal;
    }

    /*
    private static void backPropagate(NeuralNetwork network, double[] input, double[] classLabels) {

        // Output layer
        for(int i=0; i < network.outputLayer.size; i++){
            /* TODO: needs to be refactored into `double[] err; err[i] = derivativeMSE(activ[i]) * derivativeActivFun(activ[i]);` /
            // error for single neuron = (derivative of MSE loss function) * (derivative of activation function)
            network.outputLayer.errors[i] = (network.outputLayer.activations[i]-classLabels[i])*network.outputLayer.activations[i]*(1-network.outputLayer.activations[i]);
            network.outputLayer.biasGrads[i] += network.outputLayer.errors[i];
        }
        
        // move backwards through each hidden layer, starting from output layer 
        Layer nextLayer = network.outputLayer;
        for(int l=network.hiddenLayers.length-1; l >= 0; l--) {
            // for each node in curr layer
            for(int i=0; i < network.hiddenLayers[l].size; i++) {
                double wtdSumErr = 0.f;
                for(int j=0; j < nextLayer.errors.length; j++){
                    nextLayer.weightGrads[j][i] += nextLayer.errors[j]*network.hiddenLayers[l].activations[i];
                    wtdSumErr += nextLayer.weights[j][i]*nextLayer.errors[j];
                }
                network.hiddenLayers[l].errors[i] = wtdSumErr*network.hiddenLayers[l].activations[i]*(1-network.hiddenLayers[l].activations[i]);
                network.hiddenLayers[l].biasGrads[i] += network.hiddenLayers[l].errors[i];
            }
                        
            nextLayer = network.hiddenLayers[l];
        }

        // finally, move back through the 1st hidden layer to the input
        for(int i=0; i<input.length; i++){
            for(int j=0; j<nextLayer.size; j++) nextLayer.weightGrads[j][i] += nextLayer.errors[j]*input[i];
        }
    }
    */

    /* TODO: Referenced in `train()` but not yet implemented */
    private static void printClassifyAccuracy(int[] actualCorrect, int[] expectedCorrect) {}

    /* TODO: Referenced in `train()` but not yet implemented */
    private static void printWeights(NeuralNetwork network) {}

    /*
    private static void updateWeightsFromGrads(NeuralNetwork network, int batchSize, double learnRate) {
        double c = learnRate/(double)batchSize;
        for(int i=0; i<network.hiddenLayers.length; i++){
            for(int j=0; j<network.hiddenLayers[i].size; j++){
                for(int k=0; k<network.hiddenLayers[i].prevLayerSize; k++) network.hiddenLayers[i].weights[j][k] -= c*network.hiddenLayers[i].weightGrads[j][k];
                network.hiddenLayers[i].biases[j] -= c*network.hiddenLayers[i].biasGrads[j];
            }
        }

        for(int i=0; i<network.outputLayer.size; i++){
            for(int j=0; j<network.outputLayer.prevLayerSize; j++) network.outputLayer.weights[i][j] -= c*network.outputLayer.weightGrads[i][j];
            network.outputLayer.biases[i] -= c*network.outputLayer.biasGrads[i];
        }
    }
    */

    /* TODO need to verify */
    private static void updateWeightsAndBiases(NeuralNetwork network, Gradients grads, int batchSize, double learnRate) {
        double c = learnRate / (double) batchSize;
        for(int i=0; i < network.hiddenLayers.length; i++) {
            for(int j=0; j < network.hiddenLayers[i].size(); j++) {
                for(int k=0; k < network.hiddenLayers[i].prevLayerSize(); k++)
                    network.hiddenLayers[i].weights[j][k] -= c * grads.toHidLayer()[i].bias()[j];
            }
        }
    }

    //private static void clearCurrGrads(NeuralNetwork network) {
    //    for(int l=0; l<network.hiddenLayers.length; l++) network.hiddenLayers[l].clearGrads();
    //    network.outputLayer.clearGrads();
    //}

    private static double computeCost(double[] activations, double[] label) {
        double diffSum = 0.f;
        for(int i=0; i < activations.length; i++) diffSum += Math.pow(label[i]-activations[i], 2);
        return 0.5f*diffSum;
    }

    public static int classifyOutput(double[] activations) {
        int pick = 0;
        for(int i=1; i<activations.length; i++){
            if(activations[i] > activations[pick]) pick = i;
        }
        return pick;
    }




    /* TODO: 
        need to separate so that outermost `epoch` loop occurs in a `NetworkContainer` static method 
        that calls `batchTrainNetworkOnDataset(...)` a number of times equaling `epochs` so that a tracker
        can be returned each epoch, the stats can be printed to console from outside the network when desired
        each epoch and can be collected to show trends without requiring the network be responsible for printing

        User <--> CLI <--> NetworkContainer <--> NeuralNetwork/DataSets 
        
        NetworkContainer responsible for retrieving data from NeuralNetwork/DataSets + format into strings and returns string to CLI
        CLI responsible for printing strings returned by NetworkContainer  
    */
   /*
    public static void batchTrainOnInputs(NeuralNetwork network,
                                          int batchSize,
                                          double learnRate, 
                                          double[][] inputs, 
                                          double[][] labels, 
                                          int[] randIdxs, 
                                          NetworkTracker tracker) {
        for(int j=0; j < inputs.length;) {
            // verify enough inputs for next batch (skip if not full batch)
            if((inputs.length-j) >= batchSize){
                for(int k=0; k < batchSize; j++, k++) {
                    feedForward(network, inputs[randIdxs[j]]);
                    
                    if(tracker != null)
                        trackOutput(tracker, 
                                    randIdxs[j], 
                                    labels[randIdxs[j]], 
                                    network.outputLayer.activations);

                    backPropagate(network, inputs[randIdxs[j]], labels[randIdxs[j]]);
                }
                // TODO can delete this method since container now owns batch training helper method
                //updateWeightsAndBiases(network, batchSize, learnRate);
            }
        }
    }
    */

    /*
    // TODO: should be `testOnInputs(NeuralNetwork network, double[][] inputs, double[][] labels, NetworkTracker tracker)`
    public static void testOnInputs(NeuralNetwork network, DataSet dataset, NetworkTracker tracker) {
        for(int j=0; j < dataset.size(); j++){
            feedForward(network, dataset.inputs()[j]);
            trackOutput(tracker, j, dataset.labels()[j], network.outputLayer.activations);
        }
    }
    */



    /*
    private static void trackOutput(NetworkTracker tracker, int caseIdx, double[] label, double[] activations) {
        int expected = classifyOutput(label);
        int actual = classifyOutput(activations);

        if(actual == expected) {
            tracker.countCorrect(expected);
        } else {
            tracker.countMiss(expected, actual, activations, caseIdx);
        }
    }
    */



    public void randomizeWeights() {
        Random rand = new Random();
        for(int l=0; l<this.hiddenLayers.length; l++){
            for(int i=0; i<this.hiddenLayers[l].size; i++){
                for(int j=0; j<this.hiddenLayers[l].prevLayerSize; j++) this.hiddenLayers[l].weights[i][j] = rand.nextDouble()*2-1;
                this.hiddenLayers[l].biases[i] = rand.nextDouble()*2-1;
            }
        }

        for(int i=0; i<this.outputLayer.size; i++){
            for(int j=0; j<this.outputLayer.prevLayerSize; j++) this.outputLayer.weights[i][j] = rand.nextDouble()*2-1;
            this.outputLayer.biases[i] = rand.nextDouble()*2-1;
        }

        this.isTrained = false;
    }

    //public void resetAllGradients() {
    //    for(int i=0; i < this.hiddenLayers.length; i++) this.hiddenLayers[i].clearGrads();
    //    this.outputLayer.clearGrads();
    //}


    public String name() {return this.name;}

    public void changeName(String newName) {
        this.name = newName;
    }

    public int inputSize() {return this.config.inputSize();}

    public int outputSize() {return this.config.outputSize();}

    public boolean isTrained() {return this.isTrained;}

    public NetworkConfig config() {return this.config;}

    /* TODO: not yet implemented */
    public void adjustInputSize(int newSize) {}
    
    /* TODO: not yet implemented */
    public void adjustOutputSize(int newSize) {}

    public void saveNetwork(String filename) {
        new NetworkSnapshot(this.name, 
                            this.config, 
                            this.hiddenLayers, 
                            this.outputLayer, 
                            this.isTrained)
                    .saveSnapshot(filename);

        /* TODO: verify logic */
        
        // checks for `$WORK_DIR/resources/networks/` directory and create if does not exist
        // then writes snapshot to disk in `/resources/networks/`
    }

    public static NeuralNetwork loadNetwork(String name) {
        NeuralNetwork network = new NeuralNetwork();

        NetworkSnapshot snapshot = NetworkSnapshot.loadSnapshot(name);
        network.name = snapshot.name();
        network.config = snapshot.copyConfig();

        LayersSnapshot layers = snapshot.layersSnapshot();
        network.hiddenLayers = layers.hiddenLayers();
        network.outputLayer = layers.outputLayer();

        return network;
    }

    public static NetworkContainer defaultMnistNetwork() {
        NeuralNetwork network = new NeuralNetwork("Default MNIST Digit Classifier", NetworkConfig.defaultMnistConfig());
        network.randomizeWeights();

        DataSet trainData = DataSet.defaultMnistTrainingSet();
        DataSet testData = DataSet.defaultMnistTestingSet();

        return new NetworkContainer(network, trainData, testData);
    }
}