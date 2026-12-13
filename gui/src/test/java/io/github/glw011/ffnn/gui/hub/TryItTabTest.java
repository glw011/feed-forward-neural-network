package io.github.glw011.ffnn.gui.hub;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.time.Instant;
import java.util.List;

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
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Messages;

class TryItTabTest {
    @TempDir Path dir;

    @Test
    void guessesOnlyForTrainedNetworksAndOnlyOnceSomethingIsDrawn() throws Exception {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                AppContext ctx = AppContext.create(AppConfig.get(), new AppPreferences(new MemoryPreferenceStore()),
                        new Workspace(dir).ensureCreated(), Messages.load(AppConfig.get()));
                NetworkStructure s = NetworkStructure.of(784, List.of(8), 10);
                NetworkDocument doc = NetworkDocument.createNew("N", s, SettingsLimits.DEFAULT_TRAINING, 1);
                ctx.session().open(doc);
                TryItTab tab = new TryItTab(HubContext.create(ctx));
                tab.documentChanged(doc);
                assertThat(tab.canvas().isEnabled()).isFalse();
                assertThat(tab.guessText()).isEqualTo("Nothing to guess with yet");

                TrainingRun run = new TrainingRun("r", 1, 1, 1, doc.settings(), Instant.EPOCH, 1, List.of(),
                        TrainingRun.Outcome.COMPLETED);
                doc.recordTrainingRun(run);
                doc.applyTrainedWeights(Network.create(s, 2), run.origin());
                tab.documentChanged(doc);
                assertThat(tab.canvas().isEnabled()).isTrue();
                assertThat(tab.guessText()).isEqualTo("Draw a digit!");

                tab.canvas().stroke(140, 40, 140, 240);
                tab.refreshGuess();
                assertThat(tab.guessText()).matches("I think it's a \\d");

                tab.canvas().clear();
                tab.refreshGuess();
                assertThat(tab.guessText()).isEqualTo("Draw a digit!");
                ctx.tasks().close();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    @Test
    void theCanvasGivesInkWhereTheBrushWent() {
        var canvas = new io.github.glw011.ffnn.gui.widgets.DrawingCanvas();
        assertThat(canvas.isBlank()).isTrue();
        canvas.stroke(50, 50, 200, 50);
        double[] ink = canvas.ink();
        int w = io.github.glw011.ffnn.gui.widgets.DrawingCanvas.RESOLUTION;
        assertThat(ink[50 * w + 100]).isEqualTo(1.0);
        assertThat(ink[150 * w + 100]).isZero();
        assertThat(canvas.isBlank()).isFalse();
        canvas.clear();
        assertThat(java.util.Arrays.stream(canvas.ink()).sum()).isZero();
    }
}
