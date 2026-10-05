package src.network.components;

import java.util.Random;

import src.network.config.TrainingConfig;

import src.network.config.TestingConfig;
import src.network.data.DataSet;
import src.network.data.DataSetType;
import src.network.stats.NetworkTracker;
import src.network.stats.NetworkTrainTracker;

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
        NeuralNetwork.testOnInputs(this.network, this.testingData, tracker);
    }

    public void performTrainingEpochs() {
        NetworkTracker tracker;
        if(trainingConfig.trackEpochs())
            tracker = new NetworkTrainTracker(network.outputSize(), trainingConfig.epochs());
        else tracker = null;
        
        for(int epoch=0; epoch < trainingConfig.epochs(); epoch++) {
            randomizeIndices(this.trainingData.indices());
            network.resetAllGradients();
            
            // track accuracy for final epoch unless already tracking training output
            if(tracker == null && (epoch+1) == trainingConfig.epochs()) {
                tracker = new NetworkTracker(network.outputSize());
            }

            NeuralNetwork.batchTrainOnInputs(this.network,
                                             this.trainingConfig.batchSize(), 
                                             this.trainingConfig.learnRate(), 
                                             this.trainingData.inputs(), 
                                             this.trainingData.labels(), 
                                             this.trainingData.indices(), 
                                             tracker);

            if(tracker instanceof NetworkTrainTracker trainTracker)
                trainTracker.endCurrEpoch();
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
