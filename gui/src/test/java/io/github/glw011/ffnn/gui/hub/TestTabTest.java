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

class TestTabTest {
    @TempDir Path dir;

    @Test
    void showsTheScoreOfTheCurrentWeights() throws Exception {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                AppContext ctx = AppContext.create(AppConfig.get(), new AppPreferences(new MemoryPreferenceStore()),
                        new Workspace(dir).ensureCreated(), Messages.load(AppConfig.get()));
                NetworkStructure s = NetworkStructure.of(4, List.of(3), 3);
                NetworkDocument doc = NetworkDocument.createNew("N", s, SettingsLimits.DEFAULT_TRAINING, 1);
                TrainingRun run = new TrainingRun("r", 1, 1, 1, doc.settings(), Instant.EPOCH, 1, List.of(), TrainingRun.Outcome.COMPLETED);
                doc.recordTrainingRun(run);
                doc.applyTrainedWeights(Network.create(s, 1), run.origin());
                doc.recordTest(io.github.glw011.ffnn.gui.hub.TestTabTest.record(run));
                ctx.session().open(doc);
                TestTab tab = new TestTab(HubContext.create(ctx));
                tab.documentChanged(doc);
                assertThat(tab.headlineText()).startsWith("80");
                tab.grid().setSize(tab.grid().getPreferredSize());
                assertThat(tab.grid().getToolTipText(new java.awt.event.MouseEvent(tab.grid(), 0, 0, 0, 1, 1, 0, false)))
                        .isNull();   // label margin, not a cell
                ctx.tasks().close();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    static io.github.glw011.ffnn.app.document.TestRecord record(TrainingRun run) {
        var wrong = List.of(new io.github.glw011.ffnn.engine.eval.Misclassification(0, 0, 1, new double[3]),
                new io.github.glw011.ffnn.engine.eval.Misclassification(5, 2, 1, new double[3]));
        var r = new io.github.glw011.ffnn.engine.eval.TestResult(10, new int[] {4, 3, 3}, new int[] {3, 3, 2},
                new int[][] {{3, 1, 0}, {0, 3, 0}, {0, 1, 2}}, wrong);
        return new io.github.glw011.ffnn.app.document.TestRecord(Instant.EPOCH, "MNIST test", run.origin(), 1,
                SettingsLimits.DEFAULT_TRAINING, r);
    }
}
