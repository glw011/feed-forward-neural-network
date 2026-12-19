package io.github.glw011.ffnn.app.data;

import java.util.Objects;

import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.engine.train.Samples;

/** Lets the engine train on or test with a {@link Dataset} without copying it. */
public final class DatasetSamples implements Samples {
    private final Dataset dataset;
    private final int classCount;

    public DatasetSamples(Dataset dataset) {
        this(dataset, dataset.classCount());
    }

    /**
     * Presents the dataset as having {@code classCount} classes, so that a dataset whose labels use only
     * some of a network's outputs (e.g. digits 0-8 for a 10-output network) can train or test it.
     *
     * @throws IllegalArgumentException if {@code classCount} is smaller than the dataset's
     */
    public DatasetSamples(Dataset dataset, int classCount) {
        this.dataset = Objects.requireNonNull(dataset);
        if (classCount < dataset.classCount()) {
            throw new IllegalArgumentException("The dataset has " + dataset.classCount() + " classes, more than " + classCount);
        }
        this.classCount = classCount;
    }

    public Dataset dataset() { return dataset; }

    @Override public int size() { return dataset.size(); }
    @Override public int inputSize() { return dataset.inputSize(); }
    @Override public int classCount() { return classCount; }
    @Override public void copyInput(int i, double[] dest) { dataset.copyInput(i, dest); }
    @Override public int label(int i) { return dataset.label(i); }
}
