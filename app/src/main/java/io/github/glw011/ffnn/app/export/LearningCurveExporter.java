package io.github.glw011.ffnn.app.export;

import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.Locale;

import io.github.glw011.ffnn.app.document.EpochRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.results.CsvWriter;

/** SPEC §6.3: the per-epoch metrics of one training trial (FR-62). */
public final class LearningCurveExporter implements Exporter {
    public static final String ID = "learningCurve";

    @Override public String id() { return ID; }

    @Override public boolean canExport(ExportSource source) {
        return source.run() != null && !source.run().epochs().isEmpty();
    }

    @Override public String fileName(ExportSource source) {
        return FileNames.forOrigin(source.networkName(), source.run().origin(), "epochs");
    }

    @Override public void write(ExportSource source, Writer out) throws IOException {
        TrainingRun run = source.run();
        out.write(CsvWriter.BOM);
        out.write(CsvWriter.line(List.of("epoch", "train_loss", "train_accuracy_pct", "test_accuracy_pct", "seconds"))
                + CsvWriter.NEWLINE);
        for (EpochRecord e : run.epochs()) {
            out.write(CsvWriter.line(List.of(String.valueOf(e.epoch()), String.format(Locale.ROOT, "%.4f", e.trainLoss()),
                    CsvWriter.pct(e.trainAccuracy()), e.testAccuracy() == null ? "" : CsvWriter.pct(e.testAccuracy()),
                    CsvWriter.fixed2(e.seconds()))) + CsvWriter.NEWLINE);
        }
    }
}
