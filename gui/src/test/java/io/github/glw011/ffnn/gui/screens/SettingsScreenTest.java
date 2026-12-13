package io.github.glw011.ffnn.gui.screens;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.session.WorkspaceMover;
import io.github.glw011.ffnn.gui.support.Messages;

class SettingsScreenTest {
    @TempDir Path dir;

    /** Moving opens a log file in the new workspace; close it so the temp folder can be deleted (Windows). */
    @org.junit.jupiter.api.AfterEach
    void closeLog() {
        io.github.glw011.ffnn.gui.support.Logs.uninstall();
    }

    interface Body {
        void run(AppContext ctx) throws Exception;
    }

    void onUiThread(Body body) throws Exception {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                AppContext ctx = AppContext.create(AppConfig.get(), new AppPreferences(new MemoryPreferenceStore()),
                        new Workspace(dir.resolve("ws")).ensureCreated(), Messages.load(AppConfig.get()));
                body.run(ctx);
                ctx.tasks().close();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    @Test
    void changesAreSavedStraightAway() throws Exception {
        onUiThread(ctx -> {
            SettingsScreen s = new SettingsScreen(ctx);
            assertThat(s.advancedBox().isSelected()).isFalse();
            s.advancedBox().doClick();
            assertThat(ctx.prefs().advancedMode()).isTrue();
            s.largeText().doClick();
            assertThat(ctx.prefs().fontSize()).isEqualTo(AppPreferences.FontSize.LARGE);
            s.darkTheme().doClick();
            assertThat(ctx.prefs().theme()).isEqualTo(AppPreferences.Theme.DARK);
        });
    }

    @Test
    void showsChangesMadeElsewhere() throws Exception {
        onUiThread(ctx -> {
            SettingsScreen s = new SettingsScreen(ctx);
            ctx.prefs().setAdvancedMode(true); // e.g. the toolbar switch
            s.load();
            assertThat(s.advancedBox().isSelected()).isTrue();
        });
    }

    @Test
    void aboutShowsTheVersionFromAppProperties() throws Exception {
        onUiThread(ctx -> assertThat(new AboutScreen(ctx).versionText()).contains(AppConfig.get().version()));
    }

    @Test
    void movingGoesIntoAnAppNamedFolder() {
        String app = AppConfig.get().name();
        Path documents = dir.resolve("Documents");
        assertThat(WorkspaceMover.destinationFor(documents, AppConfig.get())).isEqualTo(documents.resolve(app));
        assertThat(WorkspaceMover.destinationFor(documents.resolve(app), AppConfig.get())).isEqualTo(documents.resolve(app));
    }

    @Test
    void movingTakesEverythingAndRemembersTheNewPlace() throws Exception {
        Workspace ws = new Workspace(dir.resolve("old")).ensureCreated();
        Files.writeString(ws.networks().resolve("a.nnet.json"), "{}");
        AppPreferences prefs = new AppPreferences(new MemoryPreferenceStore());
        Workspace moved = WorkspaceMover.move(ws, dir.resolve("new"), prefs);
        assertThat(moved.networks().resolve("a.nnet.json")).exists();
        assertThat(dir.resolve("old")).doesNotExist();
        assertThat(prefs.workspacePath()).contains(moved.root());
    }

    @Test
    void aFailedMoveChangesNothing() throws Exception {
        Workspace ws = new Workspace(dir.resolve("old")).ensureCreated();
        Path occupied = Files.createDirectories(dir.resolve("occupied"));
        Files.writeString(occupied.resolve("x.txt"), "x");
        AppPreferences prefs = new AppPreferences(new MemoryPreferenceStore());
        assertThatThrownBy(() -> WorkspaceMover.move(ws, occupied, prefs)).isInstanceOf(java.io.IOException.class);
        assertThat(ws.root()).exists();
        assertThat(prefs.workspacePath()).isEmpty();
    }
}
