package io.github.glw011.ffnn.gui.support;

import java.awt.Component;
import java.awt.EventQueue;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JOptionPane;

/**
 * Friendly error dialogs (FR-98): what happened and what to do, never a stack trace. The full details
 * go to the log file in the workspace {@code logs/} folder.
 */
public final class ErrorReporter {
    private static final Logger LOG = Logger.getLogger(ErrorReporter.class.getName());

    private final Messages messages;
    private final Path logsDir;
    private final AtomicBoolean showingUnexpected = new AtomicBoolean();

    public ErrorReporter(Messages messages, Path logsDir) {
        this.messages = messages;
        this.logsDir = logsDir;
    }

    /**
     * Logs {@code cause} (if any) and shows a dialog. Safe to call from any thread.
     *
     * @param whatHappened one plain sentence, e.g. "Couldn't save "My net"."
     * @param whatToDo     one plain sentence the student can act on
     */
    public void show(Component parent, String whatHappened, String whatToDo, Throwable cause) {
        LOG.log(Level.WARNING, whatHappened, cause);
        if (!EventQueue.isDispatchThread()) {
            EventQueue.invokeLater(() -> showDialog(parent, whatHappened, whatToDo, cause != null));
        } else {
            showDialog(parent, whatHappened, whatToDo, cause != null);
        }
    }

    /** Text of the dialog; package-private for tests. */
    String dialogText(String whatHappened, String whatToDo, boolean logged) {
        StringBuilder sb = new StringBuilder(whatHappened).append("\n\n").append(whatToDo);
        if (logged) sb.append("\n\n").append(messages.get("error.logged", logsDir));
        return sb.toString();
    }

    private void showDialog(Component parent, String whatHappened, String whatToDo, boolean logged) {
        JOptionPane.showMessageDialog(parent, dialogText(whatHappened, whatToDo, logged), messages.get("error.title"),
                JOptionPane.ERROR_MESSAGE);
    }

    /**
     * Catches anything not handled elsewhere, logs it, and shows one friendly dialog at a time
     * instead of crashing.
     */
    public void installUncaughtExceptionHandler() {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            LOG.log(Level.SEVERE, "Uncaught exception on " + thread.getName(), error);
            if (!showingUnexpected.compareAndSet(false, true)) return;
            EventQueue.invokeLater(() -> {
                try {
                    showDialog(null, messages.get("error.unexpected.what"), messages.get("error.unexpected.todo"), true);
                } finally {
                    showingUnexpected.set(false);
                }
            });
        });
    }
}
