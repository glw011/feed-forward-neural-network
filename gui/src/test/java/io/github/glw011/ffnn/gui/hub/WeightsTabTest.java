package io.github.glw011.ffnn.gui.hub;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Component;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.document.TrainingStatus;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore;
import io.github.glw011.ffnn.app.weights.WeightsCsv;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Messages;

class WeightsTabTest {
    private static final NetworkStructure SHAPE = NetworkStructure.of(4, List.of(3), 2);
    private static final Instant NOW = Instant.parse("2026-12-19T12:00:00Z");

    @TempDir Path dir;

    /** Answers the tab's questions from a script and remembers what it was told. */
    static final class FakePrompts implements WeightsTab.Prompts {
        Path saveTo;
        Path openFrom;
        int answer;
        final List<String> confirmations = new ArrayList<>();
        final List<String> problems = new ArrayList<>();
        Path saved;

        @Override public Path saveTo(Component parent, Path suggested) { return saveTo != null ? saveTo : suggested; }
        @Override public Path openFrom(Component parent, Path folder) { return openFrom; }
        @Override public int confirmReplace(Component parent, String message) { confirmations.add(message); return answer; }
        @Override public void saved(Component parent, Path written) { saved = written; }
        @Override public void problem(Component parent, String what, String detail) { problems.add(what + " " + detail); }
    }

    private interface UiTest {
        void run(AppContext ctx, HubContext hub) throws Exception;
    }

    private void onEdt(UiTest test) throws Exception {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            AppContext ctx = null;
            try {
                ctx = AppContext.create(AppConfig.get(), new AppPreferences(new MemoryPreferenceStore()),
                        new Workspace(dir.resolve("ws")).ensureCreated(), Messages.load(AppConfig.get()));
                test.run(ctx, HubContext.create(ctx));
            } catch (Throwable t) {
                failure[0] = t;
            } finally {
                if (ctx != null) ctx.tasks().close();
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    private static NetworkDocument trained(String name) {
        NetworkDocument doc = NetworkDocument.createNew(name, SHAPE, SettingsLimits.DEFAULT_TRAINING, 1);
        TrainingRun run = new TrainingRun("20261219-100000", 2, 3, 1, doc.settings(), Instant.EPOCH, 1, List.of(),
                TrainingRun.Outcome.COMPLETED);
        doc.recordTrainingRun(run);
        doc.applyTrainedWeights(Network.create(SHAPE, 9), run.origin());
        doc.recordTest(TestTabTest.record(run));
        return doc;
    }

    @Test
    void showsWhereTheWeightsCameFromAndALayerSummary() throws Exception {
        onEdt((ctx, hub) -> {
            NetworkDocument doc = trained("N");
            ctx.session().open(doc);
            WeightsTab tab = new WeightsTab(hub, new FakePrompts(), Clock.fixed(NOW, ZoneOffset.UTC));
            tab.documentChanged(doc);
            assertThat(tab.originText()).contains("trial 2").contains("20261219-100000");
            assertThat(tab.layerModel().getRowCount()).isEqualTo(2);
            assertThat(tab.layerModel().getValueAt(0, 0)).isEqualTo("Hidden layer 1");
            assertThat(tab.layerModel().getValueAt(0, 2)).isEqualTo("12");   // 3 neurons × 4 inputs
            assertThat(tab.layerModel().getValueAt(1, 0)).isEqualTo("Output layer");
        });
    }

    @Test
    void exportsTheWeightsToTheChosenFile() throws Exception {
        onEdt((ctx, hub) -> {
            NetworkDocument doc = trained("N");
            ctx.session().open(doc);
            FakePrompts prompts = new FakePrompts();
            prompts.saveTo = dir.resolve("out/mine");   // no extension: .csv is added
            WeightsTab tab = new WeightsTab(hub, prompts, Clock.systemUTC());
            tab.exportButton().doClick();
            assertThat(prompts.saved).isEqualTo(dir.resolve("out/mine.csv"));
            assertThat(Files.readString(prompts.saved)).startsWith("# ffnn-weights v1, structure=4-3-2");
        });
    }

    @Test
    void importAsksFirstNamingWhatWillBeReplaced() throws Exception {
        Path file = WeightsCsv.export(Network.create(SHAPE, 5), dir.resolve("friend.csv"));
        onEdt((ctx, hub) -> {
            NetworkDocument doc = trained("Best Net");
            ctx.session().open(doc);
            FakePrompts prompts = new FakePrompts();
            prompts.openFrom = file;
            prompts.answer = 2;   // cancel
            WeightsTab tab = new WeightsTab(hub, prompts, Clock.fixed(NOW, ZoneOffset.UTC));
            tab.importButton().doClick();
            assertThat(prompts.confirmations).singleElement().asString()
                    .contains("\"Best Net\"").contains("trial 2 of run 20261219-100000").contains("test score 80")
                    .contains("\"friend.csv\"");
            assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED);

            prompts.answer = 0;   // replace
            tab.importButton().doClick();
            assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED_IMPORTED);
            assertThat(doc.history().imports()).hasSize(1);
            assertThat(doc.network().layer(0).weights()).isDeepEqualTo(Network.create(SHAPE, 5).layer(0).weights());
            assertThat(tab.noticeText()).contains("Loaded the weights from friend.csv");
            assertThat(tab.describeOrigin(doc)).contains("loaded from friend.csv");
        });
    }

    @Test
    void aFileForOtherLayersIsRefusedWithoutAsking() throws Exception {
        Path file = WeightsCsv.export(Network.create(NetworkStructure.of(4, List.of(7), 2), 5), dir.resolve("big.csv"));
        onEdt((ctx, hub) -> {
            NetworkDocument doc = trained("N");
            ctx.session().open(doc);
            FakePrompts prompts = new FakePrompts();
            prompts.openFrom = file;
            WeightsTab tab = new WeightsTab(hub, prompts, Clock.systemUTC());
            tab.importButton().doClick();
            assertThat(prompts.confirmations).isEmpty();
            assertThat(prompts.problems).singleElement().asString()
                    .contains("\"big.csv\" can't be loaded").contains("Hidden layer 1 has 7 neurons in the file; this network has 3");
            assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED);
        });
    }

    @Test
    void anUntrainedNetworkLosesOnlyItsRandomWeights() throws Exception {
        onEdt((ctx, hub) -> {
            NetworkDocument doc = NetworkDocument.createNew("Fresh", SHAPE, SettingsLimits.DEFAULT_TRAINING, 1);
            ctx.session().open(doc);
            WeightsTab tab = new WeightsTab(hub, new FakePrompts(), Clock.systemUTC());
            assertThat(tab.replaceMessage(doc, Path.of("w.csv"))).contains("its random starting weights");
            assertThat(tab.describeOrigin(doc)).contains("random");
        });
    }
}
