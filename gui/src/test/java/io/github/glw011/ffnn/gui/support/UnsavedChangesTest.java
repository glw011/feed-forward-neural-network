package io.github.glw011.ffnn.gui.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.engine.model.NetworkStructure;

class UnsavedChangesTest {
    final AtomicInteger asked = new AtomicInteger();
    final AtomicInteger saves = new AtomicInteger();

    NetworkDocument dirtyDoc() {
        return NetworkDocument.createNew("Net", NetworkStructure.of(4, List.of(3), 2), SettingsLimits.DEFAULT_TRAINING, 1);
    }

    UnsavedChanges answering(UnsavedChanges.Choice choice) {
        return new UnsavedChanges((parent, name) -> {
            asked.incrementAndGet();
            assertThat(name).isEqualTo("Net");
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
}
