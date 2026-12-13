package io.github.glw011.ffnn.app.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class TaskRunnerTest {
    final TaskRunner runner = new TaskRunner(Runnable::run);

    @AfterEach
    void close() {
        runner.close();
    }

    /** Records events and completes when the task finishes. */
    static final class Recorder<P, T> implements TaskListener<P, T> {
        final List<P> progress = new CopyOnWriteArrayList<>();
        final CompletableFuture<String> outcome = new CompletableFuture<>();
        volatile T result;
        volatile Throwable error;

        @Override public void onProgress(P event) { progress.add(event); }
        @Override public void onSuccess(T r) { result = r; outcome.complete("success"); }
        @Override public void onCancelled() { outcome.complete("cancelled"); }
        @Override public void onFailure(Throwable e) { error = e; outcome.complete("failure"); }

        String await() throws Exception {
            return outcome.get(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void successDeliversProgressThenResult() throws Exception {
        Recorder<Integer, String> rec = new Recorder<>();
        runner.submit(ctx -> {
            for (int i = 1; i <= 3; i++) ctx.progress(i);
            return "done";
        }, rec);
        assertThat(rec.await()).isEqualTo("success");
        assertThat(rec.result).isEqualTo("done");
        assertThat(rec.progress).containsExactly(1, 2, 3);
        assertThat(runner.isBusy()).isFalse();
    }

    @Test
    void failureIsReported() throws Exception {
        Recorder<Void, String> rec = new Recorder<>();
        runner.submit(ctx -> { throw new IllegalArgumentException("boom"); }, rec);
        assertThat(rec.await()).isEqualTo("failure");
        assertThat(rec.error).hasMessage("boom");
    }

    @Test
    void cancelStopsTheTaskQuickly() throws Exception {
        Recorder<Void, String> rec = new Recorder<>();
        CountDownLatch started = new CountDownLatch(1);
        TaskHandle handle = runner.submit(ctx -> {
            started.countDown();
            while (true) {
                ctx.token().throwIfCancelled();
                Thread.onSpinWait();
            }
        }, rec);
        started.await(5, TimeUnit.SECONDS);
        assertThat(runner.isBusy()).isTrue();
        long t0 = System.nanoTime();
        handle.cancel();
        assertThat(rec.await()).isEqualTo("cancelled");
        assertThat((System.nanoTime() - t0) / 1e9).isLessThan(1.0);
        assertThat(handle.isDone()).isTrue();
    }

    @Test
    void onlyOneTaskAtATime() throws Exception {
        CountDownLatch release = new CountDownLatch(1);
        Recorder<Void, String> first = new Recorder<>();
        runner.submit(ctx -> { release.await(); return "first"; }, first);
        assertThatThrownBy(() -> runner.submit(ctx -> "second", new Recorder<>())).isInstanceOf(TaskBusyException.class);
        release.countDown();
        assertThat(first.await()).isEqualTo("success");

        Recorder<Void, String> third = new Recorder<>();
        runner.submit(ctx -> "third", third);
        assertThat(third.await()).isEqualTo("success");
    }
}
