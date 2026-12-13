package io.github.glw011.ffnn.gui.session;

import java.awt.Component;
import java.awt.Cursor;
import java.nio.file.Files;

import javax.swing.SwingUtilities;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.persist.NetworkFileException;
import io.github.glw011.ffnn.app.task.TaskBusyException;
import io.github.glw011.ffnn.app.task.TaskListener;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.screens.NetworkHubScreen;

/** Loads a saved network in the background and shows it in the Network hub. */
public final class NetworkOpener {
    private NetworkOpener() {}

    public static void open(AppContext ctx, Component parent, String name) {
        var m = ctx.messages();
        if (!Files.exists(ctx.networks().fileFor(name))) {
            ctx.prefs().removeRecentNetwork(name);
            ctx.errors().show(parent, m.get("open.missing", name), m.get("open.missing.todo"), null);
            return;
        }
        Component root = parent == null ? null : SwingUtilities.getRoot(parent);
        if (root != null) root.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            ctx.tasks().submit(c -> ctx.networks().load(name), new TaskListener<Void, NetworkDocument>() {
                @Override public void onSuccess(NetworkDocument doc) {
                    resetCursor();
                    show(ctx, doc);
                }

                @Override public void onFailure(Throwable e) {
                    resetCursor();
                    String what = e instanceof NetworkFileException ? e.getMessage() : m.get("open.failed", name);
                    ctx.errors().show(parent, what, m.get("open.failed.todo"), e);
                }

                private void resetCursor() {
                    if (root != null) root.setCursor(Cursor.getDefaultCursor());
                }
            });
        } catch (TaskBusyException e) {
            if (root != null) root.setCursor(Cursor.getDefaultCursor());
            ctx.errors().show(parent, m.get("busy.what"), m.get("busy.todo"), null);
        }
    }

    /** Makes {@code doc} the open network and shows the hub. */
    public static void show(AppContext ctx, NetworkDocument doc) {
        ctx.session().open(doc);
        ctx.navigator().show(NetworkHubScreen.ID);
    }
}
