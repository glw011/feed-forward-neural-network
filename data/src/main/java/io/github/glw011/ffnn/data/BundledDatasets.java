package io.github.glw011.ffnn.data;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

import io.github.glw011.ffnn.data.read.IdxReader;

/**
 * The MNIST datasets bundled inside the app. Each is loaded the first time it's needed and then kept
 * in memory for the rest of the session. Thread-safe.
 */
public final class BundledDatasets {
    public static final String MNIST_TRAINING_NAME = "MNIST training";
    public static final String MNIST_TEST_NAME = "MNIST test";
    public static final int MNIST_CLASSES = 10;

    private static final String DIR = "/io/github/glw011/ffnn/data/mnist/";
    /** Where the bundled MNIST data came from, for {@link DatasetMeta#source()}. */
    public static final String MNIST_SOURCE = "MNIST (LeCun, Cortes, Burges), CC BY-SA 3.0";
    public static final int MNIST_TRAINING_SIZE = 60_000;
    public static final int MNIST_TEST_SIZE = 10_000;
    public static final ImageShape MNIST_SHAPE = new ImageShape(28, 28);

    private static Dataset mnistTraining;
    private static Dataset mnistTest;

    private BundledDatasets() {}

    /** The 60,000 MNIST training images. */
    public static synchronized Dataset mnistTraining() {
        if (mnistTraining == null) {
            mnistTraining = load(MNIST_TRAINING_NAME, DatasetRole.TRAINING, "train-images-idx3-ubyte.gz", "train-labels-idx1-ubyte.gz");
        }
        return mnistTraining;
    }

    /** The 10,000 MNIST test images. */
    public static synchronized Dataset mnistTest() {
        if (mnistTest == null) {
            mnistTest = load(MNIST_TEST_NAME, DatasetRole.TEST, "t10k-images-idx3-ubyte.gz", "t10k-labels-idx1-ubyte.gz");
        }
        return mnistTest;
    }

    /** Credit and license text for MNIST, for the About screen. */
    public static String mnistAttribution() {
        try (InputStream in = resource("ATTRIBUTION.txt")) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Dataset load(String name, DatasetRole role, String images, String labels) {
        try (InputStream img = resource(images); InputStream lbl = resource(labels)) {
            return Dataset.create(name, role, MNIST_SOURCE, IdxReader.read(img, lbl), MNIST_CLASSES, null);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load the bundled " + name + " data", e);
        }
    }

    private static InputStream resource(String file) {
        InputStream in = BundledDatasets.class.getResourceAsStream(DIR + file);
        if (in == null) {
            throw new IllegalStateException("The bundled MNIST file " + file
                    + " is missing. Rebuild with ./gradlew build (it downloads the data).");
        }
        return in;
    }
}
