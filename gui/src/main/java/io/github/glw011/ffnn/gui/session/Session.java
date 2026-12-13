package io.github.glw011.ffnn.gui.session;

import java.awt.Component;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.logging.Logger;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.persist.NetworkFileException;
import io.github.glw011.ffnn.app.persist.NetworkRepository;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.gui.support.ErrorReporter;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.UnsavedChanges;

/** The network that is open right now (at most one), and saving it. Use on the event thread. */
public final class Session {
    private static final Logger LOG = Logger.getLogger(Session.class.getName());

    private final NetworkRepository repository;
    private final AppPreferences prefs;
    private final Messages messages;
    private final ErrorReporter errors;
    private final UnsavedChanges unsaved;
    private final List<Consumer<NetworkDocument>> listeners = new ArrayList<>();
    private NetworkDocument current;

    public Session(NetworkRepository repository, AppPreferences prefs, Messages messages, ErrorReporter errors,
                   UnsavedChanges unsaved) {
        this.repository = repository;
        this.prefs = prefs;
        this.messages = messages;
        this.errors = errors;
        this.unsaved = unsaved;
    }

    /** The open network, or null. */
    public NetworkDocument current() {
        return current;
    }

    /** Makes {@code doc} the open network and remembers it as recent. */
    public void open(NetworkDocument doc) {
        current = doc;
        prefs.addRecentNetwork(doc.name());
        prefs.setLastNetwork(doc.name());
        fire();
    }

    /** Forgets the open network (without saving). */
    public void close() {
        if (current == null) return;
        current = null;
        fire();
    }

    /**
     * Saves the open network. On failure shows a friendly error and returns false.
     */
    public boolean save(Component parent) {
        if (current == null) return true;
        long start = System.nanoTime();
        try {
            repository.save(current);
            LOG.fine(() -> "Saved " + current.name() + " in " + (System.nanoTime() - start) / 1_000_000 + " ms");
            return true;
        } catch (IOException e) {
            String reason = e instanceof NetworkFileException ? e.getMessage() : messages.get("save.failed", current.name());
            errors.show(parent, reason, messages.get("save.failed.todo"), e);
            return false;
        }
    }

    /** The unsaved-changes check (FR-13): true if it's OK to move on from the open network. */
    public boolean confirmLeave(Component parent) {
        return unsaved.confirmLeave(parent, current, () -> save(parent));
    }

    /** Called with the new open network (or null) whenever it changes. */
    public void addListener(Consumer<NetworkDocument> listener) {
        listeners.add(listener);
    }

    private void fire() {
        for (Consumer<NetworkDocument> l : List.copyOf(listeners)) l.accept(current);
    }
}
