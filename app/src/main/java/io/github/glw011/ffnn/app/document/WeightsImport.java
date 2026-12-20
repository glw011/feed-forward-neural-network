package io.github.glw011.ffnn.app.document;

import java.time.Instant;
import java.util.Objects;

/**
 * Weights loaded from a CSV file (FR-92), as recorded in the history.
 *
 * @param importedAt when they were loaded
 * @param fileName   the file they came from (name only, no folder)
 */
public record WeightsImport(Instant importedAt, String fileName) {
    public WeightsImport {
        Objects.requireNonNull(importedAt);
        Objects.requireNonNull(fileName);
    }
}
