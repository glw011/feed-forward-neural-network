package io.github.glw011.ffnn.app.export;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The export formats on offer. Callers ask {@link #available} for an entry and show whatever comes back. */
public final class Exporters {
    private final List<Exporter> exporters = new ArrayList<>();

    /** The built-in formats: test details (§6.2) and learning curve (§6.3). */
    public static Exporters defaults(ZoneId zone) {
        return new Exporters().register(new TestDetailsExporter(zone)).register(new LearningCurveExporter());
    }

    public Exporters register(Exporter exporter) {
        if (find(exporter.id()).isPresent()) throw new IllegalArgumentException("Duplicate exporter " + exporter.id());
        exporters.add(exporter);
        return this;
    }

    public List<Exporter> all() {
        return Collections.unmodifiableList(exporters);
    }

    public Optional<Exporter> find(String id) {
        return exporters.stream().filter(e -> e.id().equals(id)).findFirst();
    }

    public List<Exporter> available(ExportSource source) {
        return exporters.stream().filter(e -> e.canExport(source)).toList();
    }

    /**
     * Writes the export to {@code target}, replacing it. Written to a temporary file first, so a failure never
     * leaves half a file behind.
     */
    public static Path write(Exporter exporter, ExportSource source, Path target) throws IOException {
        Path dir = target.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        // Not Files.createTempFile: that makes the file private to its owner (rw-------) on Linux and macOS.
        Path tmp = dir.resolve("." + target.getFileName() + "." + UUID.randomUUID() + ".tmp");
        try {
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                exporter.write(source, w);
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
        return target;
    }
}
