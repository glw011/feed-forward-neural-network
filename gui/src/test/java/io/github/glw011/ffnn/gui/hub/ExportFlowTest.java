package io.github.glw011.ffnn.gui.hub;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.document.EpochRecord;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.export.ExportSource;
import io.github.glw011.ffnn.app.export.LearningCurveExporter;
import io.github.glw011.ffnn.app.export.TestDetailsExporter;
import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.gui.AppContext;
import io.github.glw011.ffnn.gui.support.Messages;

class ExportFlowTest {
    @TempDir Path dir;
    AppContext ctx;
    final List<Path> suggested = new ArrayList<>();
    final List<Path> saved = new ArrayList<>();

    @BeforeEach
    void setUp() throws Exception {
        ctx = AppContext.create(AppConfig.get(), new AppPreferences(new MemoryPreferenceStore()),
                new Workspace(dir.resolve("ws")).ensureCreated(), Messages.load(AppConfig.get()));
    }

    @AfterEach
    void tearDown() {
        ctx.tasks().close();
    }

    ExportFlow flow(Path answer) {
        return new ExportFlow(ctx, (parent, s) -> {
            suggested.add(s);
            return answer;
        }, (parent, p) -> saved.add(p));
    }

    static TrainingRun run() {
        return new TrainingRun("r1", 1, 1, 1, SettingsLimits.DEFAULT_TRAINING, Instant.EPOCH, 1,
                List.of(new EpochRecord(1, 0.5, 0.8, 0.85, 1)), TrainingRun.Outcome.COMPLETED);
    }

    @Test
    void suggestsTheDetailsFolderAndWritesWhereTheStudentChose() throws Exception {
        Path target = dir.resolve("mine/curve.csv");
        var exporter = ctx.exporters().find(LearningCurveExporter.ID).orElseThrow();
        Path written = flow(target).export(null, exporter, new ExportSource("Net", null, run()));

        assertThat(suggested).containsExactly(ctx.workspace().resultDetails().resolve("Net_r1_trial1_epochs.csv"));
        assertThat(written).isEqualTo(target);
        assertThat(saved).containsExactly(target);
        assertThat(Files.readString(target)).contains("epoch,train_loss");
    }

    @Test
    void addsTheCsvEndingWhenItIsMissing() {
        var exporter = ctx.exporters().find(LearningCurveExporter.ID).orElseThrow();
        Path written = flow(dir.resolve("curve")).export(null, exporter, new ExportSource("Net", null, run()));
        assertThat(written).isEqualTo(dir.resolve("curve.csv")).exists();
    }

    @Test
    void cancellingWritesNothing() {
        var exporter = ctx.exporters().find(LearningCurveExporter.ID).orElseThrow();
        assertThat(flow(null).export(null, exporter, new ExportSource("Net", null, run()))).isNull();
        assertThat(saved).isEmpty();
    }

    @Test
    void offersTheFormatsTheEntryHas() {
        var source = new ExportSource("Net", TestTabTest.record(run()), run());
        assertThat(flow(null).available(source)).extracting(e -> e.id())
                .containsExactly(TestDetailsExporter.ID, LearningCurveExporter.ID);
        assertThat(flow(null).available(source)).allSatisfy(e -> assertThat(flow(null).label(e)).doesNotStartWith("export."));
    }
}
