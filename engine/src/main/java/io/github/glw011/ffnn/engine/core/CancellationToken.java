package io.github.glw011.ffnn.engine.core;

/** Lets another thread ask a long-running engine operation to stop. Checked between batches. */
public final class CancellationToken {
    /** A token that is never cancelled. */
    public static final CancellationToken NONE = new CancellationToken();

    private volatile boolean cancelled;

    public void cancel() {
        if (this == NONE) throw new UnsupportedOperationException("CancellationToken.NONE cannot be cancelled");
        cancelled = true;
    }

    public boolean isCancelled() {
        return cancelled;
    }

    /** @throws CancelledException if {@link #cancel()} has been called */
    public void throwIfCancelled() {
        if (cancelled) throw new CancelledException();
    }
}
