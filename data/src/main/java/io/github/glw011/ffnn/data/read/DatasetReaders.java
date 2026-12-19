package io.github.glw011.ffnn.data.read;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import io.github.glw011.ffnn.data.DatasetFormatException;

/** The available dataset readers. Add a format by calling {@link #register}. */
public final class DatasetReaders {
    private static final List<DatasetReader> READERS = new CopyOnWriteArrayList<>(
            List.of(new IdxReader(), new MnistCsvReader()));

    private DatasetReaders() {}

    public static void register(DatasetReader reader) {
        READERS.add(reader);
    }

    public static List<DatasetReader> all() {
        return List.copyOf(READERS);
    }

    /** The reader with this {@link DatasetReader#id()}, if registered. */
    public static java.util.Optional<DatasetReader> byId(String id) {
        return READERS.stream().filter(r -> r.id().equals(id)).findFirst();
    }

    /** The first reader that accepts {@code files}. */
    public static DatasetReader forFiles(List<Path> files) throws IOException {
        for (DatasetReader reader : READERS) if (reader.accepts(files)) return reader;
        StringBuilder msg = new StringBuilder("These files aren't in a supported format. Supported formats:");
        for (DatasetReader r : READERS) msg.append("\n  - ").append(r.description());
        throw new DatasetFormatException(msg.toString());
    }
}
