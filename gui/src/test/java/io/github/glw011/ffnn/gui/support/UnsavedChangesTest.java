package io.github.glw011.ffnn.gui.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.engine.model.NetworkStructure;

class UnsavedChangesTest {
    final AtomicInteger asked = new AtomicInteger();
    final AtomicInteger saves = new AtomicInteger();

    NetworkDocument dirtyDoc() {
        return NetworkDocument.createNew("Net", NetworkStructure.of(4, List.of(3), 2), SettingsLimits.DEFAULT_TRAINING, 1);
    }

    UnsavedChanges answering(UnsavedChanges.Choice choice) {
        return new UnsavedChanges((parent, doc) -> {
            asked.incrementAndGet();
            assertThat(doc.name()).isEqualTo("Net");
            return choice;
        });
    }

    @Test
    void savedDocumentDoesNotAsk() {
        NetworkDocument doc = dirtyDoc();
        doc.markSaved();
        assertThat(answering(UnsavedChanges.Choice.CANCEL).confirmLeave(null, doc, () -> false)).isTrue();
        assertThat(asked).hasValue(0);
    }

    @Test
    void choices() {
        assertThat(answering(UnsavedChanges.Choice.DISCARD).confirmLeave(null, dirtyDoc(), this::save)).isTrue();
        assertThat(saves).hasValue(0);
        assertThat(answering(UnsavedChanges.Choice.CANCEL).confirmLeave(null, dirtyDoc(), this::save)).isFalse();
        assertThat(saves).hasValue(0);
        assertThat(answering(UnsavedChanges.Choice.SAVE).confirmLeave(null, dirtyDoc(), this::save)).isTrue();
        assertThat(saves).hasValue(1);
        assertThat(answering(UnsavedChanges.Choice.SAVE).confirmLeave(null, dirtyDoc(), () -> false)).isFalse();
    }

    boolean save() {
        saves.incrementAndGet();
        return true;
    }

    @Test
    void messageNamesWhatWouldBeLost() {
        Messages m = Messages.load(AppConfig.get());
        NetworkDocument doc = dirtyDoc();
        assertThat(UnsavedChanges.message(m, doc)).contains("the whole network").doesNotContain("training results");
        doc.markSaved();
        doc.rename("Net 2");
        doc.updateTrainingSettings(new io.github.glw011.ffnn.engine.train.TrainingSettings(
                SettingsLimits.DEFAULT_TRAINING.epochs() + 1, SettingsLimits.DEFAULT_TRAINING.batchSize(),
                SettingsLimits.DEFAULT_TRAINING.learningRate()));
        assertThat(UnsavedChanges.message(m, doc)).contains("Net 2").contains("its new name")
                .contains("training settings you changed").doesNotContain("whole network");
        doc.markSaved();
        assertThat(doc.unsavedChanges()).isEmpty();
    }
}
