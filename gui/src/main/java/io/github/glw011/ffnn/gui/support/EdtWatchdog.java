package io.github.glw011.ffnn.gui.support;

import java.awt.AWTEvent;
import java.awt.EventQueue;
import java.awt.Toolkit;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import java.util.logging.Logger;
import java.util.stream.Collectors;

/**
 * A debugging aid for UX-5: logs every UI-thread event that takes longer than a threshold, with where the
 * UI thread was when it went over. Off unless the app is started with {@code -Dbeanmachine.edtWatchdog=200}
 * (the threshold in milliseconds). Events that open a modal dialog are not counted, because the dialog
 * keeps handling events while it is open.
 */
public final class EdtWatchdog extends EventQueue {
    private static final Logger LOG = Logger.getLogger(EdtWatchdog.class.getName());
    public static final String PROPERTY = "beanmachine.edtWatchdog";

    private static final class Frame {
        final long start = System.nanoTime();
        final AWTEvent event;
        volatile boolean nested;
        volatile StackTraceElement[] stack;

        Frame(AWTEvent event) { this.event = event; }
    }

    private final long thresholdNanos;
    private final Deque<Frame> frames = new ArrayDeque<>();
    private volatile Frame current;
    private volatile Thread edt;

    private EdtWatchdog(long thresholdMillis) {
        this.thresholdNanos = thresholdMillis * 1_000_000L;
    }

    /** Installs the watchdog if the system property asks for it. Safe to call from any thread. */
    public static void installIfRequested() {
        String value = System.getProperty(PROPERTY);
        if (value == null || value.isBlank()) return;
        long millis;
        try {
            millis = Long.parseLong(value.trim());
        } catch (NumberFormatException e) {
            millis = 200;
        }
        EdtWatchdog w = new EdtWatchdog(millis);
        Toolkit.getDefaultToolkit().getSystemEventQueue().push(w);
        Thread sampler = new Thread(w::sample, "edt-watchdog");
        sampler.setDaemon(true);
        sampler.start();
        LOG.info("UI-thread watchdog on, threshold " + millis + " ms");
    }

    @Override
    protected void dispatchEvent(AWTEvent event) {
        edt = Thread.currentThread();
        Frame outer = frames.peek();
        if (outer != null) outer.nested = true;
        Frame f = new Frame(event);
        frames.push(f);
        current = f;
        try {
            super.dispatchEvent(event);
        } finally {
            frames.pop();
            current = frames.peek();
            long took = System.nanoTime() - f.start;
            if (!f.nested && took > thresholdNanos) report(f, took);
        }
    }

    private void report(Frame f, long tookNanos) {
        String where = f.stack == null ? "(not sampled)" : Arrays.stream(f.stack).limit(25)
                .map(e -> "    at " + e).collect(Collectors.joining("\n"));
        String message = "UI thread busy for " + tookNanos / 1_000_000 + " ms handling "
                + f.event.getClass().getSimpleName() + " " + f.event.paramString() + "\n" + where;
        LOG.warning(message);
        System.err.println("[edt-watchdog] " + message);
    }

    private void sample() {
        while (true) {
            try {
                Thread.sleep(25);
            } catch (InterruptedException e) {
                return;
            }
            Frame f = current;
            Thread t = edt;
            if (f != null && t != null && f.stack == null && !f.nested
                    && System.nanoTime() - f.start > thresholdNanos) {
                f.stack = t.getStackTrace();
            }
        }
    }
}
