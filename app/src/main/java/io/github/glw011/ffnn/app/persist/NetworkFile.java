package io.github.glw011.ffnn.app.persist;

import java.util.List;

/**
 * The {@code .nnet.json} file format, version 1 (SPEC §6.5). These records mirror the file exactly
 * and are converted to and from the app's model by {@link NetworkFileMapper}, so the model can change
 * without silently changing the file format. Add fields only; never rename or remove them.
 */
final class NetworkFile {
    private NetworkFile() {}

    static final int FORMAT_VERSION = 1;

    /**
     * {@code trainingDataset} (added with custom datasets) is the id of the dataset the network learns from; missing means MNIST.
     * Field order matters: {@code formatVersion} and {@code summary} come first so listing can stop early. */
    record Root(int formatVersion, Summary summary, String appVersion, String name, String savedAt,
                Structure structure, Settings trainingSettings, String status, Origin weightsOrigin,
                double[][][] weights, double[][] biases, HistoryDto history, String trainingDataset) {}

    record Summary(String name, int hiddenLayers, List<Integer> hiddenSizes, String structure, String status,
                   Double bestAccuracy, int tests) {}

    record Structure(int inputSize, List<Integer> hiddenSizes, int outputSize, String hiddenActivation,
                     String outputActivation, String loss, String hiddenInitializer, String outputInitializer) {}

    record Settings(int epochs, int batchSize, double learningRate) {}

    record Origin(String runId, int trial) {}

    /** {@code imports} was added with weights import; missing means none. */
    record HistoryDto(List<Run> trainingRuns, List<Test> tests, List<Import> imports) {}

    record Import(String importedAt, String fileName) {}

    record Run(String runId, int trial, int trialsInRun, long seed, Settings settings, String startedAt,
               double trainSeconds, List<Epoch> epochs, String outcome) {}

    record Epoch(int epoch, double trainLoss, double trainAccuracy, Double testAccuracy, double seconds) {}

    record Test(String timestamp, String datasetName, Origin origin, Integer trial, Settings settingsUsed,
                Result result) {}

    record Result(int total, int[] perClassTotal, int[] perClassCorrect, int[][] confusion, List<Miss> misclassifications) {}

    record Miss(int index, int trueLabel, int predictedLabel, double[] probabilities) {}
}
