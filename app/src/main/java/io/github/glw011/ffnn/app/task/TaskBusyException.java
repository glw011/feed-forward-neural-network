package io.github.glw011.ffnn.app.task;

/** Thrown when a task is submitted while another is still running. */
public class TaskBusyException extends IllegalStateException {
    public TaskBusyException() {
        super("Another task is still running. Wait for it to finish or cancel it first.");
    }
}
