package io.github.glw011.ffnn.app;

import java.util.Random;

import io.github.glw011.ffnn.engine.components.NeuralNetwork;
import io.github.glw011.ffnn.engine.config.TrainingConfig;
import io.github.glw011.ffnn.engine.config.TestingConfig;
import io.github.glw011.ffnn.data.DataSet;
import io.github.glw011.ffnn.data.DataSetType;
import io.github.glw011.ffnn.engine.stats.NetworkTracker;
import io.github.glw011.ffnn.engine.stats.NetworkTrainTracker;
import io.github.glw011.ffnn.engine.training.Gradients;

import static io.github.glw011.ffnn.engine.components.NeuralNetwork.feedForward;
import static io.github.glw011.ffnn.engine.components.NeuralNetwork.backPropagate;
import static io.github.glw011.ffnn.engine.components.NeuralNetwork.classifyOutput;

public class NetworkContainer {
    NeuralNetwork network;

    DataSet trainingData;
    TrainingConfig trainingConfig;

    DataSet testingData;
    TestingConfig testingConfig;

    public NetworkContainer() {
        this.network = null;

        this.trainingData = null;
        this.trainingConfig = TrainingConfig.defaultConfig();

        this.testingData = null;
        this.testingConfig = TestingConfig.defaultConfig();
    }

    public NetworkContainer(NeuralNetwork network, DataSet trainingData, DataSet testingData) {
        this.network = network;
        this.trainingData = trainingData;
        this.testingData = testingData;
    }

    public NeuralNetwork network() {return this.network;}
    public DataSet trainingData() {return this.trainingData;}
    public DataSet testingData() {return this.testingData;}

    public void setNetwork(NeuralNetwork network) {this.network = network;}
    public void setTrainingData(DataSet trainingData) {this.trainingData = trainingData;}
    public void setTestingData(DataSet testingData) {this.testingData = testingData;}
    
    public boolean loadNetwork(String networkFilename) {
        /* TODO: Not implemented 
                method is passed a valid "mynet.nn" filename 
                needs to: 
                    import/create NeuralNetwork importedNetwork from that file 
                    this.setNetwork(importedNetwork)
                    return true
                otherwise
                    return false 
        */
       return false;
    }



    public void performTestRun() {
        if(this.testingData == null || this.testingData.type() != DataSetType.TEST) 
            throw new UnknownError("testing dataset is null or not of type `TEST`");

        NetworkTracker tracker = new NetworkTracker(this.network.outputSize());
        // TODO: container should own everything, calling static feedForward method + additional testing logic
        //NeuralNetwork.testOnInputs(this.network, this.testingData, tracker);
    }

    public void performMiniBatchTraining() {
        double[] activsOut;

        NetworkTracker tracker;
        Gradients[] epochGrads;
        if(this.trainingConfig.trackEpochs()) {
            tracker = new NetworkTrainTracker(network.outputSize(), trainingConfig.epochs());
            epochGrads = new Gradients[this.trainingConfig.epochs()];
        } else {
            tracker = null;
            epochGrads = null;
        }

        Gradients grads = new Gradients(this.network.config());

        for(int epoch=0; epoch < this.trainingConfig.epochs(); epoch++) {
            randomizeIndices(this.trainingData.indices());
            
            // track accuracy for final epoch unless already tracking training output
            if(tracker == null && (epoch+1) == this.trainingConfig.epochs()) {
                tracker = new NetworkTracker(network.outputSize());
            }
            
            for(int j=0; j < this.trainingData.inputs().length;) {
                if((this.trainingData.inputs().length-j) >= this.trainingConfig.batchSize()) { // verify enough inputs for next batch (skip if not full batch)
                    for(int k=0; k < this.trainingConfig.batchSize(); j++, k++) {
                        activsOut = feedForward(this.network, this.trainingData.inputs()[this.trainingData.indices()[j]]);
                        
                        if(tracker != null)
                            tracker.trackOutput(this.trainingData.indices()[j], 
                                                classifyOutput(this.trainingData.labels()[this.trainingData.indices()[j]]), 
                                                classifyOutput(activsOut), 
                                                activsOut);
    
                        backPropagate(this.network, 
                                      this.trainingData.inputs()[this.trainingData.indices()[j]], 
                                      this.trainingData.labels()[this.trainingData.indices()[j]], 
                                      grads);
                    }
                    /* TODO need to finish remainder of mini batch sgd train alg after updating weights*/
                    //updateWeightsAndBiases(network, batchSize, learnRate);
                }
            }

            if(this.trainingConfig.trackEpochs()) {
                if(tracker instanceof NetworkTrainTracker trainTracker)
                    trainTracker.endCurrEpoch();

                epochGrads[epoch] = grads;
                grads = new Gradients(this.network.config());
            } else grads.clear();
        }


    }



    /**
     * Shuffles contents of an int array of indices using Fisher-Yates algorithm
     * @param indices
     */
    private static void randomizeIndices(int[] indices) {
        Random rand = new Random();

        int j;
        int temp;
        for(int i=indices.length-1; i > 0; i--) {
            j = rand.nextInt(i+1);
            temp = indices[i];
            indices[i] = indices[j];
            indices[j] = temp;
        }
    }
}
