package io.github.glw011.ffnn.app.export;

import java.io.IOException;
import java.io.Writer;

/**
 * One export format. New formats implement this and are added to {@link Exporters}; callers only ever ask the
 * registry which exporters fit an entry, so they never change when a format is added.
 */
public interface Exporter {
    /** Stable id, e.g. {@code details}. Also the message-key suffix for the menu label. */
    String id();

    /** Whether this exporter has anything to write for the entry. */
    boolean canExport(ExportSource source);

    /** The suggested file name (no folder), e.g. {@code Deep_20261213-140000_trial2_details.csv}. */
    String fileName(ExportSource source);

    /** Writes the whole file, including any byte-order mark. */
    void write(ExportSource source, Writer out) throws IOException;
}
