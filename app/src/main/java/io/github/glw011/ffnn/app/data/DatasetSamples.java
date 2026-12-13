package io.github.glw011.ffnn.app.data;

import java.util.Objects;

import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.engine.train.Samples;

/** Lets the engine train on or test with a {@link Dataset} without copying it. */
public final class DatasetSamples implements Samples {
    private final Dataset dataset;

    public DatasetSamples(Dataset dataset) {
        this.dataset = Objects.requireNonNull(dataset);
    }

    public Dataset dataset() { return dataset; }

    @Override public int size() { return dataset.size(); }
    @Override public int inputSize() { return dataset.inputSize(); }
    @Override public int classCount() { return dataset.classCount(); }
    @Override public void copyInput(int i, double[] dest) { dataset.copyInput(i, dest); }
    @Override public int label(int i) { return dataset.label(i); }
}
