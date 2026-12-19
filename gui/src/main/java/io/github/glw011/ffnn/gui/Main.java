package io.github.glw011.ffnn.gui;

import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.JavaPreferenceStore;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.gui.support.Appearance;
import io.github.glw011.ffnn.gui.support.EdtWatchdog;
import io.github.glw011.ffnn.gui.support.Logs;
import io.github.glw011.ffnn.gui.support.Messages;

/** Starts the desktop app. */
public final class Main {
    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    private Main() {}

    public static void main(String[] args) {
        AppConfig config = AppConfig.get();
        System.setProperty("apple.awt.application.name", config.name());
        System.setProperty("flatlaf.uiScale.allowScaleDown", "false");
        AppPreferences prefs = new AppPreferences(JavaPreferenceStore.forApp(config.id()));
        Messages messages = Messages.load(config);

        Workspace workspace = openWorkspace(config, prefs);
        if (workspace == null) {
            SwingUtilities.invokeLater(() -> {
                Appearance.apply(prefs);
                Path where = prefs.workspacePath().orElse(Workspace.defaultLocation(config));
                JOptionPane.showMessageDialog(null, messages.get("error.workspace", where), config.name(),
                        JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            });
            return;
        }
        Logs.install(workspace.logs());
        LOG.info(() -> "Starting " + config.name() + " " + config.version() + " on Java " + Runtime.version()
                + ", workspace " + workspace.root());

        EdtWatchdog.installIfRequested();
        SwingUtilities.invokeLater(() -> {
            Appearance.apply(prefs);
            Appearance.follow(prefs); // once per run, not per window: Move workspace opens a new window
            openWindow(config, prefs, workspace, messages);
        });
    }

    /** Builds everything that depends on the workspace and shows the main window (on the UI thread). */
    public static MainFrame openWindow(AppConfig config, AppPreferences prefs, Workspace workspace, Messages messages) {
        AppContext context = AppContext.create(config, prefs, workspace, messages);
        context.errors().installUncaughtExceptionHandler();
        MainFrame frame = new MainFrame(context);
        frame.setVisible(true);
        return frame;
    }

    /** The workspace from preferences, falling back to the default location; null if neither works. */
    private static Workspace openWorkspace(AppConfig config, AppPreferences prefs) {
        Path preferred = prefs.workspacePath().orElse(null);
        if (preferred != null) {
            try {
                return new Workspace(preferred).ensureCreated();
            } catch (IOException e) {
                LOG.log(Level.WARNING, "Workspace " + preferred + " unusable; using the default location", e);
            }
        }
        try {
            return new Workspace(Workspace.defaultLocation(config)).ensureCreated();
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Default workspace unusable", e);
            return null;
        }
    }
}
