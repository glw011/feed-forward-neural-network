package io.github.glw011.ffnn.gui.hub;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Component;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsChange;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.document.TrainingStatus;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.gui.hub.TrainingSettingsEditor.Outcome;
import io.github.glw011.ffnn.gui.support.Messages;

class TrainingSettingsEditorTest {
    final Messages m = Messages.load(AppConfig.get());
    final List<SettingsChange> asked = new ArrayList<>();
    boolean answer;

    TrainingSettingsEditor editor() {
        return new TrainingSettingsEditor(m, new TrainingSettingsEditor.Prompts() {
            @Override public boolean continueEditing(Component parent) { return true; }

            @Override public boolean confirm(Component parent, SettingsChange change) {
                asked.add(change);
                return answer;
            }
        });
    }

    static NetworkDocument untrained() {
        return NetworkDocument.createNew("N", NetworkStructure.of(4, List.of(3), 3), SettingsLimits.DEFAULT_TRAINING, 1);
    }

    static NetworkDocument trained() {
        NetworkDocument doc = untrained();
        TrainingRun run = new TrainingRun("r", 1, 1, 1, doc.settings(), Instant.EPOCH, 1, List.of(), TrainingRun.Outcome.COMPLETED);
        doc.recordTrainingRun(run);
        doc.applyTrainedWeights(Network.create(doc.structure(), 1), run.origin());
        doc.markSaved();
        return doc;
    }

    @Test
    void untrainedNetworksChangeWithoutAsking() {
        NetworkDocument doc = untrained();
        assertThat(editor().save(null, doc, new TrainingSettings(10, 32, 0.1))).isEqualTo(Outcome.APPLIED);
        assertThat(asked).isEmpty();
        assertThat(doc.settings().epochs()).isEqualTo(10);
        assertThat(doc.status()).isEqualTo(TrainingStatus.UNTRAINED);
    }

    @Test
    void trainedNetworksAskAndGoBackKeepsEverything() {
        NetworkDocument doc = trained();
        answer = false;
        assertThat(editor().save(null, doc, new TrainingSettings(10, 64, 0.1))).isEqualTo(Outcome.GO_BACK);
        assertThat(asked).hasSize(1);
        assertThat(asked.get(0).changes()).extracting(Object::toString).containsExactly("Epochs: 5 → 10", "Batch size: 32 → 64");
        assertThat(doc.settings()).isEqualTo(SettingsLimits.DEFAULT_TRAINING);
        assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED);
        assertThat(doc.isDirty()).isFalse();
    }

    @Test
    void confirmingAppliesAndNeedsRetraining() {
        NetworkDocument doc = trained();
        answer = true;
        assertThat(editor().save(null, doc, new TrainingSettings(5, 32, 0.05))).isEqualTo(Outcome.APPLIED);
        assertThat(doc.settings().learningRate()).isEqualTo(0.05);
        assertThat(doc.status()).isEqualTo(TrainingStatus.NEEDS_RETRAINING);
        assertThat(doc.isDirty()).isTrue();
    }

    @Test
    void noRealChangeClosesWithoutTheSecondWarning() {
        NetworkDocument doc = trained();
        assertThat(editor().save(null, doc, new TrainingSettings(5, 32, 0.1))).isEqualTo(Outcome.NO_CHANGE);
        assertThat(asked).isEmpty();
        assertThat(doc.isDirty()).isFalse();
    }

    @Test
    void theQuestionListsOldAndNewValuesInTheStudentsWords() {
        SettingsChange change = SettingsChange.between(SettingsLimits.DEFAULT_TRAINING, new TrainingSettings(10, 32, 0.05));
        String text = TrainingSettingsEditor.confirmText(m, change);
        assertThat(text).contains("<b>Epochs:</b> 5 → 10").contains("<b>Learning rate:</b> 0.1 → 0.05")
                .doesNotContain("Batch size").doesNotContain("settings.");
    }

    @org.junit.jupiter.api.io.TempDir java.nio.file.Path dir;

    @Test
    void theEditButtonIsOnlyThereInAdvancedMode() throws Exception {
        Throwable[] failure = new Throwable[1];
        javax.swing.SwingUtilities.invokeAndWait(() -> {
            try {
                var prefs = new io.github.glw011.ffnn.app.prefs.AppPreferences(new io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore());
                var ctx = io.github.glw011.ffnn.gui.AppContext.create(AppConfig.get(), prefs,
                        new io.github.glw011.ffnn.app.workspace.Workspace(dir).ensureCreated(), m);
                ctx.session().open(trained());
                TrainTab tab = new TrainTab(HubContext.create(ctx));
                assertThat(tab.editSettingsButton().isVisible()).isFalse();
                prefs.setAdvancedMode(true);
                assertThat(tab.editSettingsButton().isVisible()).isTrue();
                prefs.setAdvancedMode(false);
                assertThat(tab.editSettingsButton().isVisible()).isFalse();
                ctx.tasks().close();
            } catch (Throwable t) {
                failure[0] = t;
            }
        });
        if (failure[0] != null) throw new AssertionError(failure[0]);
    }
}
