package io.github.glw011.ffnn.gui.session;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.persist.NetworkRepository;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.gui.support.ErrorReporter;
import io.github.glw011.ffnn.gui.support.UnsavedChanges;

class SessionTest {
    @TempDir Path dir;
    Workspace workspace;
    NetworkRepository repo;
    AppPreferences prefs;
    UnsavedChanges.Choice answer = UnsavedChanges.Choice.SAVE;
    final List<String> changes = new ArrayList<>();
    Session session;

    @BeforeEach
    void setUp() throws IOException {
        workspace = new Workspace(dir).ensureCreated();
        repo = new NetworkRepository(workspace);
        prefs = new AppPreferences(new MemoryPreferenceStore());
        var messages = TestMessages.empty();
        session = new Session(repo, prefs, messages, new ErrorReporter(messages, workspace.logs()) {
            @Override public void show(java.awt.Component p, String what, String todo, Throwable cause) {
                changes.add("error: " + what);
            }
        }, new UnsavedChanges((parent, name) -> answer));
        session.addListener(d -> changes.add(d == null ? "closed" : "opened " + d.name()));
    }

    static NetworkDocument doc(String name) {
        return NetworkDocument.createNew(name, NetworkStructure.of(4, List.of(3), 2), SettingsLimits.DEFAULT_TRAINING, 1);
    }

    @Test
    void openRemembersRecentAndLast() {
        session.open(doc("A"));
        session.open(doc("B"));
        assertThat(prefs.recentNetworks()).containsExactly("B", "A");
        assertThat(prefs.lastNetwork()).contains("B");
        assertThat(session.current().name()).isEqualTo("B");
        session.close();
        assertThat(session.current()).isNull();
        assertThat(changes).containsExactly("opened A", "opened B", "closed");
    }

    @Test
    void confirmLeaveSavesWhenAsked() {
        NetworkDocument d = doc("A");
        session.open(d);
        assertThat(session.confirmLeave(null)).isTrue();
        assertThat(d.isDirty()).isFalse();
        assertThat(Files.exists(repo.fileFor("A"))).isTrue();
        assertThat(session.confirmLeave(null)).isTrue(); // nothing to save now
    }

    @Test
    void cancelKeepsEverything() {
        NetworkDocument d = doc("A");
        session.open(d);
        answer = UnsavedChanges.Choice.CANCEL;
        assertThat(session.confirmLeave(null)).isFalse();
        assertThat(d.isDirty()).isTrue();
        assertThat(session.current()).isSameAs(d);
        assertThat(Files.exists(repo.fileFor("A"))).isFalse();
    }

    @Test
    void failedSaveShowsAnErrorAndBlocksLeaving() throws IOException {
        Files.delete(workspace.networks());
        Files.writeString(workspace.networks(), "a file where the folder should be");
        session.open(doc("A"));
        assertThat(session.confirmLeave(null)).isFalse();
        assertThat(changes).anyMatch(s -> s.startsWith("error: "));
    }

    /** Messages with no text: every lookup returns its key. */
    static final class TestMessages {
        static io.github.glw011.ffnn.gui.support.Messages empty() {
            return io.github.glw011.ffnn.gui.support.TestAccess.messages(new Properties(), "Test");
        }
    }
}
