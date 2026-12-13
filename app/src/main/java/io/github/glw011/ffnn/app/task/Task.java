package io.github.glw011.ffnn.app.task;

/**
 * A long-running piece of work (training, testing, loading) that runs off the UI thread.
 *
 * @param <P> progress event type
 * @param <T> result type
 */
@FunctionalInterface
public interface Task<P, T> {
    /**
     * Does the work. Implementations should call {@link TaskContext#token()}'s
     * {@code throwIfCancelled()} often enough that cancelling takes effect within a second.
     */
    T run(TaskContext<P> context) throws Exception;
}
