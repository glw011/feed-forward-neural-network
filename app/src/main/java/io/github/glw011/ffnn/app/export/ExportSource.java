package io.github.glw011.ffnn.app.export;

import java.util.Objects;

import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;

/**
 * What to export: one history entry of a network. A test, a training trial, or both (a trial and the test that
 * followed it). Exporters say which entries they can handle.
 *
 * @param networkName the network's name, used in the file name
 * @param test        a test from the history, or null
 * @param run         a training trial from the history, or null
 */
public record ExportSource(String networkName, TestRecord test, TrainingRun run) {
    public ExportSource {
        Objects.requireNonNull(networkName, "networkName");
        if (test == null && run == null) throw new IllegalArgumentException("Nothing to export");
    }
}
