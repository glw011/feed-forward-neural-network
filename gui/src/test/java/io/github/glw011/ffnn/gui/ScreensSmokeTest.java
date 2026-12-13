package io.github.glw011.ffnn.gui;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.gui.nav.Screen;
import io.github.glw011.ffnn.gui.screens.HomeScreen;
import io.github.glw011.ffnn.gui.screens.NetworkHubScreen;
import io.github.glw011.ffnn.gui.screens.NewNetworkScreen;
import io.github.glw011.ffnn.gui.screens.OpenScreen;
import io.github.glw011.ffnn.gui.support.Appearance;
import io.github.glw011.ffnn.gui.support.Messages;

/** Builds every screen headlessly and shows each one, in both modes, to catch startup errors. */
class ScreensSmokeTest {
    @TempDir Path dir;

    @Test
    void everyScreenBuildsAndShows() throws Exception {
        Workspace ws = new Workspace(dir).ensureCreated();
        AppPreferences prefs = new AppPreferences(new MemoryPreferenceStore());
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                Appearance.apply(prefs);
                AppContext ctx = AppContext.create(AppConfig.get(), prefs, ws, Messages.load(AppConfig.get()));
                List<Screen> screens = List.of(new HomeScreen(ctx), new OpenScreen(ctx), new NewNetworkScreen(ctx),
                        new NetworkHubScreen(ctx));
                screens.forEach(ctx.navigator()::register);
                for (boolean advanced : new boolean[] {false, true, false}) {
                    prefs.setAdvancedMode(advanced);
                    for (Screen s : screens) assertThat(ctx.navigator().show(s.id())).isTrue();
                }
                ctx.tasks().close();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    @Test
    void workspaceIsUsable() throws IOException {
        assertThat(new Workspace(dir).ensureCreated().networks()).isDirectory();
    }
}
