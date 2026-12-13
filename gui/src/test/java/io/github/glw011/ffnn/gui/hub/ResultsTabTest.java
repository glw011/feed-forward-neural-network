package io.github.glw011.ffnn.gui.hub;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.gui.support.Messages;

class ResultsTabTest {
    @org.junit.jupiter.api.io.TempDir java.nio.file.Path dir;
    private final Messages m = Messages.load(AppConfig.get());

    @Test
    void listsTestsAndUnstableTrialsNewestFirstAndStarsTheCurrentWeights() {
        NetworkStructure s = NetworkStructure.of(4, List.of(3), 3);
        NetworkDocument doc = NetworkDocument.createNew("N", s, SettingsLimits.DEFAULT_TRAINING, 1);
        TrainingRun t1 = new TrainingRun("r", 1, 2, 7, doc.settings(), Instant.ofEpochSecond(10), 1, List.of(),
                TrainingRun.Outcome.COMPLETED);
        TrainingRun t2 = new TrainingRun("r", 2, 2, 8, doc.settings(), Instant.ofEpochSecond(20), 1, List.of(),
                TrainingRun.Outcome.UNSTABLE);
        doc.recordTrainingRun(t1);
        doc.recordTrainingRun(t2);
        doc.applyTrainedWeights(Network.create(s, 1), t1.origin());
        TestRecord test = TestTabTest.record(t1);
        doc.recordTest(new TestRecord(Instant.ofEpochSecond(15), test.datasetName(), t1.origin(), 1,
                test.settingsUsed(), test.result()));

        List<ResultsTab.Row> rows = ResultsTab.rows(doc, m);

        assertThat(rows).hasSize(2);
        assertThat(rows.get(0).trial()).isEqualTo("2 / 2");
        assertThat(rows.get(0).seed()).isEqualTo("8");
        assertThat(rows.get(0).score()).startsWith("Unstable");
        assertThat(rows.get(0).current()).isFalse();
        assertThat(rows.get(1).trial()).isEqualTo("1 / 2");
        assertThat(rows.get(1).score()).startsWith("80");
        assertThat(rows.get(1).current()).isTrue();
        assertThat(rows.get(0).run()).isEqualTo(t2);
        assertThat(rows.get(0).test()).isNull();
        assertThat(rows.get(1).run()).isEqualTo(t1);
        assertThat(rows.get(1).test()).isNotNull();
    }

    @Test
    void exportIsOfferedOnlyForASelectedRowWithSomethingToExport() throws Exception {
        Throwable[] failure = new Throwable[1];
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            try {
                var ctx = io.github.glw011.ffnn.gui.AppContext.create(AppConfig.get(),
                        new io.github.glw011.ffnn.app.prefs.AppPreferences(new io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore()),
                        new io.github.glw011.ffnn.app.workspace.Workspace(dir).ensureCreated(), m);
                NetworkStructure s = NetworkStructure.of(4, List.of(3), 3);
                NetworkDocument doc = NetworkDocument.createNew("N", s, SettingsLimits.DEFAULT_TRAINING, 1);
                TrainingRun unstableNoEpochs = new TrainingRun("r", 1, 1, 7, doc.settings(), Instant.ofEpochSecond(10), 1,
                        List.of(), TrainingRun.Outcome.UNSTABLE);
                doc.recordTrainingRun(unstableNoEpochs);
                ctx.session().open(doc);
                ResultsTab tab = new ResultsTab(HubContext.create(ctx));
                tab.documentChanged(doc);
                assertThat(tab.selectedSource()).isEmpty(); // nothing selected
                tab.select(0);
                assertThat(tab.selectedSource()).isEmpty(); // no epochs and no test: nothing to export

                TrainingRun done = new TrainingRun("r2", 1, 1, 8, doc.settings(), Instant.ofEpochSecond(20), 1,
                        List.of(new io.github.glw011.ffnn.app.document.EpochRecord(1, 0.5, 0.8, 0.85, 1)),
                        TrainingRun.Outcome.COMPLETED);
                doc.recordTrainingRun(done);
                doc.recordTest(TestTabTest.record(done));
                tab.documentChanged(doc);
                tab.select(1); // newest first: the unstable trial (10 s), then the test (dated at 0 s)
                assertThat(tab.selectedSource()).hasValueSatisfying(src -> {
                    assertThat(src.run()).isEqualTo(done);
                    assertThat(src.test()).isNotNull();
                });
                ctx.tasks().close();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    @Test
    void anEmptyHistoryHasNoRows() {
        NetworkDocument doc = NetworkDocument.createNew("N", NetworkStructure.of(4, List.of(), 3),
                SettingsLimits.DEFAULT_TRAINING, 1);
        assertThat(ResultsTab.rows(doc, m)).isEmpty();
    }
}
