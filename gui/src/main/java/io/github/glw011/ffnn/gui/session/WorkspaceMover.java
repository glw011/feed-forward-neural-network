package io.github.glw011.ffnn.gui.session;

import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.gui.support.Logs;

/**
 * Moves the workspace (FR-95). The student picks a folder; everything moves into an app-named folder
 * inside it. The log file is closed first (Windows can't move an open file) and opened again afterwards.
 */
public final class WorkspaceMover {
    private static final Logger LOG = Logger.getLogger(WorkspaceMover.class.getName());

    private WorkspaceMover() {}

    /**
     * Where the workspace goes for a chosen folder: an app-named folder inside it (so picking "Documents"
     * doesn't fill Documents itself), unless the chosen folder already has the app's name.
     */
    public static Path destinationFor(Path chosen, AppConfig config) {
        Path name = chosen.getFileName();
        if (name != null && name.toString().equalsIgnoreCase(config.name())) return chosen;
        return chosen.resolve(config.name());
    }

    /**
     * Moves everything and remembers the new place. Call off the UI thread. On failure the original
     * workspace is untouched and still in use.
     */
    public static Workspace move(Workspace from, Path to, AppPreferences prefs) throws IOException {
        Logs.uninstall();
        try {
            Workspace moved = from.moveTo(to);
            prefs.setWorkspacePath(moved.root());
            Logs.install(moved.logs());
            LOG.info(() -> "Moved the workspace from " + from.root() + " to " + moved.root());
            return moved;
        } catch (IOException | RuntimeException e) {
            Logs.install(from.logs());
            LOG.log(Level.WARNING, "Couldn't move the workspace to " + to, e);
            throw e;
        }
    }
}
