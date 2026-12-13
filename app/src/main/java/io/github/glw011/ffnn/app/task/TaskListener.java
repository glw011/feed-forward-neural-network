package io.github.glw011.ffnn.app.task;

/**
 * Receives a task's events. All methods are called on the {@link TaskRunner}'s callback executor
 * (the Swing event thread in the GUI). Exactly one of the three finishing methods is called.
 */
public interface TaskListener<P, T> {
    default void onProgress(P event) {}

    void onSuccess(T result);

    default void onCancelled() {}

    void onFailure(Throwable error);
}
