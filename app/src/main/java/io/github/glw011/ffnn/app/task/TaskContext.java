package io.github.glw011.ffnn.app.task;

import io.github.glw011.ffnn.engine.core.CancellationToken;

/** What a running {@link Task} can use: its cancellation token and a way to report progress. */
public interface TaskContext<P> {
    CancellationToken token();

    /**
     * Sends a progress update to the task's listener (on the listener's thread). Updates may be
     * dropped when they come faster than the runner's progress interval; the latest one always arrives.
     */
    void progress(P event);

    /**
     * Sends an event that must not be dropped (e.g. "trial finished"). It is delivered in order,
     * after any progress update that was sent before it.
     */
    void event(P event);
}
