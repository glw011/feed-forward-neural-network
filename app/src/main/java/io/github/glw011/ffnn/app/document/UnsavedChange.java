package io.github.glw011.ffnn.app.document;

/** A kind of change to a {@link NetworkDocument} that isn't saved yet. */
public enum UnsavedChange {
    /** The network itself is new and has never been saved. */
    NEW,
    RENAMED,
    SETTINGS,
    TRAINING,
    TESTS,
    WEIGHTS
}
