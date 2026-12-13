package io.github.glw011.ffnn.app.task;

import io.github.glw011.ffnn.engine.core.CancellationToken;

/** A submitted task. */
public final class TaskHandle {
    private final CancellationToken token;
    private volatile boolean done;

    TaskHandle(CancellationToken token) {
        this.token = token;
    }

    /** Asks the task to stop. The listener's {@code onCancelled} runs once it has. */
    public void cancel() {
        token.cancel();
    }

    public boolean isCancelRequested() {
        return token.isCancelled();
    }

    public boolean isDone() {
        return done;
    }

    void markDone() {
        done = true;
    }
}
