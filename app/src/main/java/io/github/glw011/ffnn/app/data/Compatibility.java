package io.github.glw011.ffnn.app.data;

import io.github.glw011.ffnn.data.DatasetMeta;
import io.github.glw011.ffnn.engine.model.NetworkStructure;

/**
 * Whether a dataset can train or test a network (FR-94). Each sample must have exactly as many values as the
 * network has inputs, and every label must have an output: a dataset may use fewer classes than the network
 * has outputs (e.g. only the digits 0-8), but not more.
 *
 * @param problem       what doesn't match, or {@link Problem#NONE}
 * @param datasetValue  the dataset's number that doesn't match (values per sample or classes), or 0 if none
 * @param networkValue  the network's matching number (inputs or outputs), or 0 if none
 */
public record Compatibility(Problem problem, int datasetValue, int networkValue) {

    public enum Problem {
        NONE,
        /** Samples don't have one value per network input. */
        INPUT_SIZE,
        /** The dataset has labels the network has no output for. */
        TOO_MANY_CLASSES
    }

    public static final Compatibility OK = new Compatibility(Problem.NONE, 0, 0);

    public static Compatibility check(DatasetMeta dataset, NetworkStructure network) {
        if (dataset.inputSize() != network.inputSize()) {
            return new Compatibility(Problem.INPUT_SIZE, dataset.inputSize(), network.inputSize());
        }
        if (dataset.classCount() > network.outputSize()) {
            return new Compatibility(Problem.TOO_MANY_CLASSES, dataset.classCount(), network.outputSize());
        }
        return OK;
    }

    public static Compatibility check(DatasetInfo dataset, NetworkStructure network) {
        return check(dataset.meta(), network);
    }

    public boolean ok() {
        return problem == Problem.NONE;
    }

    /** A plain-English reason, for logs and tests. The GUI words it from {@link #problem} and the two values. */
    public String explanation() {
        return switch (problem) {
            case NONE -> "This dataset fits the network.";
            case INPUT_SIZE -> "Each example in this dataset has " + datasetValue + " numbers, but the network takes "
                    + networkValue + ".";
            case TOO_MANY_CLASSES -> "This dataset has " + datasetValue + " different answers, but the network can only give "
                    + networkValue + ".";
        };
    }
}
