package io.github.glw011.ffnn.cli.legacy;

import java.io.IOException;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.data.DatasetSamples;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.persist.NetworkRepository;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.engine.eval.Evaluator;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.Network;

/** The CLI's "current network" plus the datasets picked for it. */
public final class NetworkContainer {
    private NeuralNetwork network;
    private Network weights;
    private DataSet trainingData;
    private DataSet testingData;

    public NeuralNetwork network() { return network; }
    public DataSet trainingData() { return trainingData; }
    public DataSet testingData() { return testingData; }

    public void setNetwork(NeuralNetwork network) {
        this.network = network;
        this.weights = null;
    }

    public void setTrainingData(DataSet data) { trainingData = data; }
    public void setTestingData(DataSet data) { testingData = data; }

    /** Loads a network saved by the app, by file name ("Name.nn" or "Name"), from the default workspace. */
    public boolean loadNetwork(String fileName) {
        String name = fileName.endsWith(".nn") ? fileName.substring(0, fileName.length() - 3) : fileName;
        try {
            NetworkDocument doc = new NetworkRepository(new Workspace(Workspace.defaultLocation(AppConfig.get()))).load(name);
            var s = doc.structure();
            network = new NeuralNetwork(doc.name(), new NetworkConfig(s.inputSize(), s.outputSize(),
                    s.hiddenSizes().stream().mapToInt(Integer::intValue).toArray(), doc.settings().batchSize(),
                    doc.settings().epochs(), doc.settings().learningRate()));
            weights = doc.network();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    /** Tests the current weights (random ones if nothing was loaded) on the testing data and prints the score. */
    public void performTestRun() {
        if (network == null || testingData == null) {
            System.out.println("Choose a network and testing data first.");
            return;
        }
        if (weights == null) weights = Network.create(network.structure(), System.nanoTime());
        TestResult r = Evaluator.evaluate(weights, new DatasetSamples(testingData.dataset(), network.outputSize()));
        System.out.printf("Accuracy: %.2f%% (%d of %d correct)%n", r.accuracy() * 100, r.correct(), r.total());
    }
}
