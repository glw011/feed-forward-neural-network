package io.github.glw011.ffnn.engine.core;

/** Thrown when an operation stops because its {@link CancellationToken} was cancelled. */
public final class CancelledException extends RuntimeException {
    public CancelledException() {
        super("Cancelled", null, false, false);
    }
}
