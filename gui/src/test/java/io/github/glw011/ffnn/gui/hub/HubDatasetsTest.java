package io.github.glw011.ffnn.gui.hub;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.data.Compatibility;
import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Messages;

/** Which test datasets the hub offers, and how the Test tab's picker treats ones that don't fit. */
class HubDatasetsTest {
    @TempDir Path dir;

    private interface UiTest {
        void run() throws Exception;
    }

    private static void onEdt(UiTest test) throws Exception {
        Throwable[] failure = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                test.run();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }

    /** A CSV of {@code rows} examples with {@code values} numbers each, labels 0..classes-1. */
    private Path csv(String name, int rows, int values, int classes) throws Exception {
        StringBuilder sb = new StringBuilder();
        for (int r = 0; r < rows; r++) {
            sb.append(r % classes);
            for (int v = 0; v < values; v++) sb.append(',').append((r * 7 + v) % 256);
            sb.append('\n');
        }
        return Files.writeString(dir.resolve(name), sb.toString());
    }

    private AppContext context() throws Exception {
        return AppContext.create(AppConfig.get(), new AppPreferences(new MemoryPreferenceStore()),
                new Workspace(dir.resolve("ws")).ensureCreated(), Messages.load(AppConfig.get()));
    }

    @Test
    void offersFittingTestSetsAndRemembersTheChoice() throws Exception {
        AppContext ctx = context();
        ctx.datasets().importFiles(List.of(csv("fits.csv", 6, 784, 10)), "My Digits", DatasetRole.TEST, null);
        ctx.datasets().importFiles(List.of(csv("small.csv", 6, 16, 4)), "Tiny", DatasetRole.TEST, null);
        ctx.datasets().importFiles(List.of(csv("train.csv", 6, 784, 10)), "Practice", DatasetRole.TRAINING, null);
        onEdt(() -> {
            NetworkDocument doc = NetworkDocument.createNew("N", NetworkStructure.of(784, List.of(8), 10),
                    SettingsLimits.DEFAULT_TRAINING, 1);
            ctx.session().open(doc);
            HubContext hub = HubContext.create(ctx);

            assertThat(hub.testChoices()).extracting(c -> c.dataset().name()).containsExactly("MNIST test", "My Digits", "Tiny");
            assertThat(hub.testChoices()).extracting(c -> c.fit().problem()).containsExactly(
                    Compatibility.Problem.NONE, Compatibility.Problem.NONE, Compatibility.Problem.INPUT_SIZE);
            assertThat(hub.testDataset().name()).isEqualTo("MNIST test");
            assertThat(hub.trainingDataset()).map(DatasetInfo::name).contains("MNIST training");

            int[] heard = new int[1];
            hub.onTestDatasetChanged(() -> heard[0]++);
            hub.chooseTestDataset(ctx.datasets().findByName("My Digits").orElseThrow());
            assertThat(hub.testDataset().name()).isEqualTo("My Digits");
            assertThat(heard[0]).isEqualTo(1);

            hub.chooseTestDataset(ctx.datasets().findByName("Tiny").orElseThrow());   // doesn't fit: falls back
            assertThat(hub.testDataset().name()).isEqualTo("MNIST test");
            ctx.tasks().close();
        });
    }

    @Test
    void testTabRefusesDatasetsThatDontFitAndSaysWhy() throws Exception {
        AppContext ctx = context();
        ctx.datasets().importFiles(List.of(csv("letters.csv", 30, 784, 26)), "Letters", DatasetRole.TEST, null);
        onEdt(() -> {
            NetworkDocument doc = NetworkDocument.createNew("N", NetworkStructure.of(784, List.of(8), 10),
                    SettingsLimits.DEFAULT_TRAINING, 1);
            ctx.session().open(doc);
            HubContext hub = HubContext.create(ctx);
            TestTab tab = new TestTab(hub);
            tab.documentChanged(doc);
            @SuppressWarnings("unchecked")
            JComboBox<HubContext.TestChoice> picker = (JComboBox<HubContext.TestChoice>) find(tab.component(), "testDataset");
            assertThat(picker.getItemCount()).isEqualTo(2);
            assertThat(((HubContext.TestChoice) picker.getSelectedItem()).dataset().name()).isEqualTo("MNIST test");

            picker.setSelectedIndex(1);   // Letters: 26 answers, the network has 10
            assertThat(((HubContext.TestChoice) picker.getSelectedItem()).dataset().name()).isEqualTo("MNIST test");
            assertThat(hub.testDataset().name()).isEqualTo("MNIST test");
            assertThat(tab.noFitText()).contains("\"Letters\" can't be used").contains("26 different answers").contains("only give 10");
            ctx.tasks().close();
        });
    }

    @Test
    void aNetworkMadeFromACustomSetIsTestedOnASetThatFits() throws Exception {
        AppContext ctx = context();
        DatasetInfo practice = ctx.datasets().importFiles(List.of(csv("p.csv", 8, 16, 4)), "Tiny Practice", DatasetRole.TRAINING, null);
        ctx.datasets().importFiles(List.of(csv("t.csv", 8, 16, 4)), "Tiny Test", DatasetRole.TEST, null);
        onEdt(() -> {
            NetworkDocument doc = NetworkDocument.createNew("N", NetworkStructure.of(16, List.of(), 4),
                    SettingsLimits.DEFAULT_TRAINING, 1, practice.id());
            ctx.session().open(doc);
            HubContext hub = HubContext.create(ctx);
            assertThat(hub.trainingDataset()).contains(practice);
            assertThat(hub.testDataset().name()).isEqualTo("Tiny Test");   // MNIST test doesn't fit 16 inputs

            ctx.datasets().remove("tiny-test");
            hub.datasetsChanged();
            assertThat(hub.testDataset()).isNull();
            ctx.tasks().close();
        });
    }

    static java.awt.Component find(java.awt.Component root, String name) {
        if (name.equals(root.getName())) return root;
        if (root instanceof java.awt.Container c) {
            for (java.awt.Component child : c.getComponents()) {
                java.awt.Component found = find(child, name);
                if (found != null) return found;
            }
        }
        if (root instanceof javax.swing.JScrollPane sp && sp.getViewport().getView() != null) {
            return find(sp.getViewport().getView(), name);
        }
        return null;
    }
}
