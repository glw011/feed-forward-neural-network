package io.github.glw011.ffnn.app.workspace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.AppConfig;

class WorkspaceTest {
    @TempDir Path tmp;
    private final AppConfig config = new AppConfig("Test Lab", "test-lab", "1.0");

    @Test
    void defaultLocationPrefersDocuments() throws Exception {
        assertThat(Workspace.defaultLocation(config, tmp)).isEqualTo(tmp.resolve("Test Lab"));
        Files.createDirectory(tmp.resolve("Documents"));
        assertThat(Workspace.defaultLocation(config, tmp)).isEqualTo(tmp.resolve("Documents").resolve("Test Lab"));
    }

    @Test
    void createsAllFolders() throws Exception {
        Workspace ws = new Workspace(tmp.resolve("ws")).ensureCreated();
        for (Path p : new Path[] {ws.networks(), ws.results(), ws.resultDetails(), ws.datasets(), ws.logs(), ws.trash()}) {
            assertThat(p).isDirectory();
        }
        ws.ensureCreated();   // idempotent
    }

    @Test
    void moveCopiesEverythingThenRemovesTheOriginal() throws Exception {
        Workspace ws = new Workspace(tmp.resolve("old")).ensureCreated();
        Files.writeString(ws.networks().resolve("a.nnet.json"), "{}");
        Files.writeString(ws.results().resolve("r.csv"), "x");

        Workspace moved = ws.moveTo(tmp.resolve("new"));
        assertThat(moved.networks().resolve("a.nnet.json")).hasContent("{}");
        assertThat(moved.results().resolve("r.csv")).hasContent("x");
        assertThat(ws.root()).doesNotExist();
    }

    @Test
    void moveRefusesNonEmptyOrNestedTargetsAndLeavesOriginalIntact() throws Exception {
        Workspace ws = new Workspace(tmp.resolve("old")).ensureCreated();
        Files.writeString(ws.networks().resolve("a.nnet.json"), "{}");
        Path busy = Files.createDirectories(tmp.resolve("busy"));
        Files.writeString(busy.resolve("file.txt"), "x");

        assertThatThrownBy(() -> ws.moveTo(busy)).hasMessageContaining("empty folder");
        assertThatThrownBy(() -> ws.moveTo(ws.root().resolve("inside"))).hasMessageContaining("inside");
        assertThat(ws.networks().resolve("a.nnet.json")).exists();
        assertThat(busy.resolve("file.txt")).exists();
    }

    @Test
    void moveIntoExistingEmptyFolderWorks() throws Exception {
        Workspace ws = new Workspace(tmp.resolve("old")).ensureCreated();
        Path empty = Files.createDirectories(tmp.resolve("empty"));
        assertThat(ws.moveTo(empty).networks()).isDirectory();
    }
}
