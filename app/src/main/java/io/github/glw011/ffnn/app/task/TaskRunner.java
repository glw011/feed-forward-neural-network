package io.github.glw011.ffnn.app.task;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import io.github.glw011.ffnn.engine.core.CancellationToken;
import io.github.glw011.ffnn.engine.core.CancelledException;

/**
 * Runs one long task at a time on a background thread and reports back through a callback
 * executor (the GUI passes {@code SwingUtilities::invokeLater}; tests can pass {@code Runnable::run}).
 *
 * <p>A task that throws {@link CancelledException} ends with {@code onCancelled}. A task that wants to
 * hand back partial results after a cancel (e.g. the trials that finished) returns normally instead,
 * and its result says it was cancelled.
 */
public final class TaskRunner implements AutoCloseable {
    private final ExecutorService worker;
    private final Executor callbacks;
    private final AtomicReference<TaskHandle> current = new AtomicReference<>();

    public TaskRunner(Executor callbacks) {
        this.callbacks = callbacks;
        this.worker = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "task-runner");
            t.setDaemon(true);
            t.setPriority(Thread.NORM_PRIORITY - 1);
            return t;
        });
    }

    /** True while a task is running (from submit until just before its finishing callback). */
    public boolean isBusy() {
        TaskHandle h = current.get();
        return h != null && !h.isDone();
    }

    /**
     * Starts {@code task}.
     *
     * @throws TaskBusyException if another task is still running
     */
    public <P, T> TaskHandle submit(Task<P, T> task, TaskListener<P, T> listener) {
        CancellationToken token = new CancellationToken();
        TaskHandle handle = new TaskHandle(token);
        TaskHandle previous = current.get();
        if (previous != null && !previous.isDone()) throw new TaskBusyException();
        if (!current.compareAndSet(previous, handle)) throw new TaskBusyException();

        TaskContext<P> context = new TaskContext<>() {
            @Override public CancellationToken token() { return token; }
            @Override public void progress(P event) { callbacks.execute(() -> listener.onProgress(event)); }
        };
        worker.execute(() -> {
            Runnable finish;
            try {
                T result = task.run(context);
                finish = () -> listener.onSuccess(result);
            } catch (CancelledException e) {
                finish = listener::onCancelled;
            } catch (Throwable e) {
                finish = () -> listener.onFailure(e);
            }
            handle.markDone();
            callbacks.execute(finish);
        });
        return handle;
    }

    /** Cancels any running task and stops the background thread. */
    @Override
    public void close() {
        TaskHandle h = current.get();
        if (h != null) h.cancel();
        worker.shutdown();
        try {
            worker.awaitTermination(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
