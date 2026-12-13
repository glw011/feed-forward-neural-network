package io.github.glw011.ffnn.app.persist;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

/**
 * What the Open screen shows for each saved network, read without loading the weights (FR-11).
 *
 * @param name         network name
 * @param file         where it is saved
 * @param hiddenLayers number of hidden layers
 * @param hiddenSizes  neurons in each hidden layer
 * @param structure    e.g. "784-64-10"
 * @param status       training status name
 * @param bestAccuracy best test accuracy (0-1), or null if never tested
 * @param lastModified when the file was last saved
 * @param problem      why the file can't be opened, or null if it's fine
 */
public record NetworkSummary(String name, Path file, int hiddenLayers, List<Integer> hiddenSizes, String structure,
                             String status, Double bestAccuracy, Instant lastModified, String problem) {

    public boolean readable() {
        return problem == null;
    }
}
