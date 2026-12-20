package io.github.glw011.ffnn.gui.screens;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Messages;

class NetworkHubScreenTest {
    @TempDir Path dir;

    @Test
    void headerFollowsTheDocument() throws Exception {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                run();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    private void run() throws Exception {
        AppPreferences prefs = new AppPreferences(new MemoryPreferenceStore());
        AppContext ctx = AppContext.create(AppConfig.get(), prefs, new Workspace(dir).ensureCreated(),
                Messages.load(AppConfig.get()));
        HomeScreen home = new HomeScreen(ctx);
        NetworkHubScreen hubScreen = new NetworkHubScreen(ctx);
        ctx.navigator().register(home);
        ctx.navigator().register(hubScreen);
        ctx.navigator().show(HomeScreen.ID);

        NetworkStructure structure = NetworkStructure.of(4, List.of(3), 2);
        NetworkDocument doc = NetworkDocument.createNew("Net", structure, SettingsLimits.DEFAULT_TRAINING, 1);
        ctx.networks().save(doc);
        ctx.session().open(doc);
        ctx.navigator().show(NetworkHubScreen.ID);

        JButton needsTraining = hubScreen.hub().requireTrained(new JButton("Test"));
        assertThat(needsTraining.isEnabled()).isFalse();
        assertThat(needsTraining.getToolTipText()).isEqualTo("Train your network first!");
        assertThat(hubScreen.title()).isEqualTo("Net");
        assertThat(hubScreen.bannerShown()).isFalse();

        TrainingRun run = new TrainingRun("r", 1, 1, 1, doc.settings(), Instant.now(), 1, List.of(), TrainingRun.Outcome.COMPLETED);
        doc.recordTrainingRun(run);
        doc.applyTrainedWeights(Network.create(structure, 2), run.origin());
        assertThat(needsTraining.isEnabled()).isTrue();
        assertThat(hubScreen.title()).isEqualTo("Net  •");

        doc.updateTrainingSettings(new TrainingSettings(9, 32, 0.1));
        assertThat(hubScreen.bannerShown()).isTrue();

        hubScreen.hub().setBusy(true);
        assertThat(needsTraining.isEnabled()).isFalse();
        hubScreen.hub().setBusy(false);

        ctx.networks().save(doc);
        assertThat(hubScreen.title()).isEqualTo("Net");
        assertThat(ctx.navigator().show(HomeScreen.ID)).isTrue();
        assertThat(ctx.session().current()).isNull();
        ctx.tasks().close();
    }

    @Test
    void theWeightsTabOnlyShowsInAdvancedMode() throws Exception {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                AppPreferences prefs = new AppPreferences(new MemoryPreferenceStore());
                AppContext ctx = AppContext.create(AppConfig.get(), prefs, new Workspace(dir).ensureCreated(),
                        Messages.load(AppConfig.get()));
                NetworkHubScreen hubScreen = new NetworkHubScreen(ctx);
                assertThat(hubScreen.tabTitles()).containsExactly("Train", "Test", "Try It", "Results");
                prefs.setAdvancedMode(true);
                assertThat(hubScreen.tabTitles()).containsExactly("Train", "Test", "Try It", "Results", "Weights");
                prefs.setAdvancedMode(false);
                assertThat(hubScreen.tabTitles()).doesNotContain("Weights");
                ctx.tasks().close();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }
}
