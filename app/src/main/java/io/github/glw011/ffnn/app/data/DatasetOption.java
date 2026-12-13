package io.github.glw011.ffnn.app.data;

import java.util.List;
import java.util.Objects;
import java.util.function.Supplier;

import io.github.glw011.ffnn.data.BundledDatasets;
import io.github.glw011.ffnn.data.Dataset;

/**
 * A training/test dataset pair the student can pick. The sizes are known without loading the data,
 * so screens can show them instantly. Custom datasets (FR-93) add more options later.
 *
 * @param id         stable id
 * @param testName   name of the test set, used in history and results file names
 * @param inputSize  numbers per example (pixels for images)
 * @param classCount number of answers (10 digits for MNIST)
 * @param training   loads the training set (may take a moment; call off the UI thread)
 * @param test       loads the test set
 */
public record DatasetOption(String id, String testName, int inputSize, int classCount, int trainingSize,
                            Supplier<Dataset> training, Supplier<Dataset> test) {
    public static final String MNIST_ID = "mnist";

    public DatasetOption {
        Objects.requireNonNull(id);
        Objects.requireNonNull(testName);
        Objects.requireNonNull(training);
        Objects.requireNonNull(test);
    }

    /** The bundled MNIST handwritten digits: 28 × 28 pixels, 10 classes, 60,000 training images. */
    public static DatasetOption mnist() {
        return new DatasetOption(MNIST_ID, BundledDatasets.MNIST_TEST_NAME, 28 * 28, BundledDatasets.MNIST_CLASSES, 60_000,
                BundledDatasets::mnistTraining, BundledDatasets::mnistTest);
    }

    /** The options available now. */
    public static List<DatasetOption> available() {
        return List.of(mnist());
    }
}
