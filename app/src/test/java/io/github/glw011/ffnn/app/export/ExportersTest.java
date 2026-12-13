package io.github.glw011.ffnn.app.export;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.document.EpochRecord;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.results.CsvWriter;
import io.github.glw011.ffnn.engine.eval.Misclassification;
import io.github.glw011.ffnn.engine.eval.TestResult;

class ExportersTest {
    static final Instant T = Instant.parse("2026-12-13T14:00:00Z");
    @TempDir Path dir;
    final Exporters exporters = Exporters.defaults(ZoneOffset.UTC);

    static TrainingRun run() {
        return new TrainingRun("20261213-140000", 2, 3, 101, SettingsLimits.DEFAULT_TRAINING, T, 3.5,
                List.of(new EpochRecord(1, 0.41234, 0.8812, 0.9105, 1.234), new EpochRecord(2, 0.2, 0.93, null, 1.1),
                        new EpochRecord(3, 0.15678, 0.95555, 0.9612, 1.166)), TrainingRun.Outcome.COMPLETED);
    }

    static TestRecord test(Integer trial) {
        double[] p1 = {0.01, 0.02, 0.9, 0.07};
        double[] p2 = {0.6, 0.1, 0.1, 0.2};
        var r = new TestResult(10, new int[] {3, 3, 2, 2}, new int[] {2, 3, 2, 1}, new int[4][4],
                List.of(new Misclassification(4, 0, 2, p1), new Misclassification(9, 3, 0, p2)));
        return new TestRecord(T.plusSeconds(30), "MNIST test", run().origin(), trial, SettingsLimits.DEFAULT_TRAINING, r);
    }

    static String golden(String name) throws IOException {
        try (InputStream in = ExportersTest.class.getResourceAsStream(name)) {
            return CsvWriter.BOM + new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n").replace("\n", "\r\n");
        }
    }

    static String render(Exporter e, ExportSource s, String goldenName) throws IOException {
        StringWriter w = new StringWriter();
        e.write(s, w);
        // Regenerate with the same variable as ResultsLogTest: UPDATE_GOLDEN=<.../app/results resources dir>;
        // these files live next to it in .../app/export.
        if (System.getenv("UPDATE_GOLDEN") != null) {
            Path out = Path.of(System.getenv("UPDATE_GOLDEN")).resolve("../export");
            Files.writeString(out.resolve(goldenName), w.toString().replace("\r\n", "\n").substring(1));
        }
        return w.toString();
    }

    @Test
    void testDetailsMatchTheGoldenFile() throws IOException {
        Exporter e = exporters.find(TestDetailsExporter.ID).orElseThrow();
        ExportSource s = new ExportSource("Deep", test(2), null);
        assertThat(render(e, s, "golden_details.csv")).isEqualTo(golden("golden_details.csv"));
        assertThat(e.fileName(s)).isEqualTo("Deep_20261213-140000_trial2_details.csv");
    }

    @Test
    void learningCurveMatchesTheGoldenFile() throws IOException {
        Exporter e = exporters.find(LearningCurveExporter.ID).orElseThrow();
        ExportSource s = new ExportSource("Deep", null, run());
        assertThat(render(e, s, "golden_epochs.csv")).isEqualTo(golden("golden_epochs.csv"));
        assertThat(e.fileName(s)).isEqualTo("Deep_20261213-140000_trial2_epochs.csv");
    }

    @Test
    void laterTestsAndImportedWeightsGetTheirTimeInTheName() {
        Exporter e = exporters.find(TestDetailsExporter.ID).orElseThrow();
        assertThat(e.fileName(new ExportSource("Deep", test(null), null)))
                .isEqualTo("Deep_20261213-140000_trial2_test-20261213-140030_details.csv");
        TestRecord t = test(null);
        TestRecord imported = new TestRecord(t.timestamp(), t.datasetName(), null, null, null, t.result());
        assertThat(e.fileName(new ExportSource("Deep", imported, null))).isEqualTo("Deep_test-20261213-140030_details.csv");
    }

    @Test
    void offersOnlyWhatAnEntryHas() {
        assertThat(exporters.available(new ExportSource("N", test(2), null))).extracting(Exporter::id)
                .containsExactly(TestDetailsExporter.ID);
        assertThat(exporters.available(new ExportSource("N", test(2), run()))).extracting(Exporter::id)
                .containsExactly(TestDetailsExporter.ID, LearningCurveExporter.ID);
        TrainingRun noEpochs = new TrainingRun("r", 1, 1, 1, SettingsLimits.DEFAULT_TRAINING, T, 0, List.of(),
                TrainingRun.Outcome.UNSTABLE);
        assertThat(exporters.available(new ExportSource("N", null, noEpochs))).isEmpty();
    }

    @Test
    void newFormatsPlugInAndIdsAreUnique() {
        Exporter custom = new Exporter() {
            @Override public String id() { return "custom"; }
            @Override public boolean canExport(ExportSource s) { return true; }
            @Override public String fileName(ExportSource s) { return "x.csv"; }
            @Override public void write(ExportSource s, Writer out) throws IOException { out.write("x"); }
        };
        exporters.register(custom);
        assertThat(exporters.available(new ExportSource("N", null, run()))).contains(custom);
        assertThatThrownBy(() -> exporters.register(custom)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void writesFilesAndCreatesFolders() throws IOException {
        Exporter e = exporters.find(LearningCurveExporter.ID).orElseThrow();
        Path target = dir.resolve("details/a.csv");
        Exporters.write(e, new ExportSource("N", null, run()), target);
        Exporters.write(e, new ExportSource("N", null, run()), target); // replaces
        assertThat(Files.readString(target)).startsWith(CsvWriter.BOM + "epoch,");
        try (var files = Files.list(target.getParent())) {
            assertThat(files).containsExactly(target);
        }
    }
}
