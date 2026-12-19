package io.github.glw011.ffnn.gui;

import java.awt.EventQueue;
import java.time.ZoneId;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.data.DatasetLibrary;
import io.github.glw011.ffnn.app.persist.NetworkRepository;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.export.Exporters;
import io.github.glw011.ffnn.app.results.ResultsLog;
import io.github.glw011.ffnn.app.task.TaskRunner;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.gui.nav.Navigator;
import io.github.glw011.ffnn.gui.session.Session;
import io.github.glw011.ffnn.gui.support.AdvancedGate;
import io.github.glw011.ffnn.gui.support.ErrorReporter;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.UnsavedChanges;

/**
 * The shared services every screen uses. Created once at startup on the Swing event thread.
 *
 * @param tasks runs long work in the background; its callbacks arrive on the event thread,
 *              progress at most about 10 times a second (UX-5)
 */
public record AppContext(AppConfig config, AppPreferences prefs, Workspace workspace, NetworkRepository networks,
                         DatasetLibrary datasets, ResultsLog results, Exporters exporters, TaskRunner tasks, Messages messages, ErrorReporter errors,
                         AdvancedGate advanced, Navigator navigator, Session session) {

    /** Milliseconds between progress updates shown in the UI. */
    public static final int PROGRESS_INTERVAL_MS = 100;

    public static AppContext create(AppConfig config, AppPreferences prefs, Workspace workspace, Messages messages) {
        NetworkRepository networks = new NetworkRepository(workspace);
        ErrorReporter errors = new ErrorReporter(messages, workspace.logs());
        return new AppContext(config, prefs, workspace, networks, new DatasetLibrary(workspace), new ResultsLog(workspace, prefs::autoAppendResults),
                Exporters.defaults(ZoneId.systemDefault()),
                new TaskRunner(EventQueue::invokeLater, PROGRESS_INTERVAL_MS), messages, errors, new AdvancedGate(prefs),
                new Navigator(), new Session(networks, prefs, messages, errors, new UnsavedChanges(messages)));
    }
}
