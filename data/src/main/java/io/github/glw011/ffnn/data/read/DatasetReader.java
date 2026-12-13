package io.github.glw011.ffnn.data.read;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import io.github.glw011.ffnn.data.RawData;

/** Reads one dataset file format. Register new formats in {@link DatasetReaders}. */
public interface DatasetReader {

    /** Stable id, e.g. {@code "idx"}. */
    String id();

    /** Short description for file pickers, e.g. "MNIST-style CSV (label, then pixel values)". */
    String description();

    /** Whether this reader can read the given file(s), judged by name and/or contents. */
    boolean accepts(List<Path> files) throws IOException;

    /** Reads the file(s). Throws {@link io.github.glw011.ffnn.data.DatasetFormatException} for bad contents. */
    RawData read(List<Path> files) throws IOException;
}
