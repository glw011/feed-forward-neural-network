package io.github.glw011.ffnn.cli.legacy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.List;

import io.github.glw011.ffnn.data.BundledDatasets;
import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.data.read.DatasetReaders;

/** A dataset and what it's for, as the CLI expects it. */
public record DataSet(Dataset dataset, DataSetType type) {

    public static DataSet defaultMnistTrainingSet() {
        return new DataSet(BundledDatasets.mnistTraining(), DataSetType.TRAIN);
    }

    public static DataSet defaultMnistTestingSet() {
        return new DataSet(BundledDatasets.mnistTest(), DataSetType.TEST);
    }

    /** Reads a CSV file (or anything else a {@link DatasetReaders} reader accepts). */
    public static DataSet newDataSetFromFile(String name, DataSetType type, int classCount, String path) {
        List<Path> files = List.of(Path.of(path));
        try {
            Dataset data = Dataset.create(name, type == DataSetType.TRAIN ? DatasetRole.TRAINING : DatasetRole.TEST,
                    "Imported from " + name, DatasetReaders.forFiles(files).read(files), classCount, null);
            return new DataSet(data, type);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
