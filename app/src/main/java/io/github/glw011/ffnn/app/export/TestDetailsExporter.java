package io.github.glw011.ffnn.app.export;

import java.io.IOException;
import java.io.Writer;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import io.github.glw011.ffnn.app.results.CsvWriter;
import io.github.glw011.ffnn.engine.eval.Misclassification;
import io.github.glw011.ffnn.engine.eval.TestResult;

/** SPEC §6.2: one row per misclassified image, with the network's probability for every digit (FR-61). */
public final class TestDetailsExporter implements Exporter {
    public static final String ID = "details";
    private final ZoneId zone;

    public TestDetailsExporter(ZoneId zone) {
        this.zone = zone;
    }

    @Override public String id() { return ID; }

    @Override public boolean canExport(ExportSource source) {
        return source.test() != null;
    }

    @Override public String fileName(ExportSource source) {
        return FileNames.forTest(source.networkName(), source.test(), zone, "details");
    }

    @Override public void write(ExportSource source, Writer out) throws IOException {
        TestResult r = source.test().result();
        int classes = r.perClassTotal().length;
        List<String> header = new ArrayList<>(List.of("image_index", "true_label", "predicted_label", "confidence_pct"));
        for (int c = 0; c < classes; c++) header.add("prob_" + c);
        out.write(CsvWriter.BOM);
        out.write(CsvWriter.line(header) + CsvWriter.NEWLINE);
        for (Misclassification m : r.misclassifications()) {
            List<String> row = new ArrayList<>(List.of(String.valueOf(m.index()), String.valueOf(m.trueLabel()),
                    String.valueOf(m.predictedLabel()), CsvWriter.pct(m.confidence())));
            for (int c = 0; c < classes; c++) {
                row.add(c < m.probabilities().length ? String.format(Locale.ROOT, "%.4f", m.probabilities()[c]) : "");
            }
            out.write(CsvWriter.line(row) + CsvWriter.NEWLINE);
        }
    }
}
