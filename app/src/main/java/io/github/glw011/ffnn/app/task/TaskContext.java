package io.github.glw011.ffnn.app.task;

import io.github.glw011.ffnn.engine.core.CancellationToken;

/** What a running {@link Task} can use: its cancellation token and a way to report progress. */
public interface TaskContext<P> {
    CancellationToken token();

    /** Sends a progress event to the task's listener (on the listener's thread). */
    void progress(P event);
}
