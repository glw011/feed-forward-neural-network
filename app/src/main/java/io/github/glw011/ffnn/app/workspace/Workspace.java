package io.github.glw011.ffnn.app.workspace;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import io.github.glw011.ffnn.app.AppConfig;

/**
 * The folder where the app keeps the student's work:
 * <pre>
 * &lt;root&gt;/networks/          saved networks
 *        results/           results CSVs to open in Excel
 *        results/details/   detail and learning-curve exports
 *        datasets/          imported datasets
 *        logs/              error logs
 *        trash/             deleted networks (recoverable)
 * </pre>
 */
public final class Workspace {
    private final Path root;

    public Workspace(Path root) {
        this.root = Objects.requireNonNull(root).toAbsolutePath().normalize();
    }

    /**
     * The default location: {@code ~/Documents/<app name>} if a Documents folder exists,
     * otherwise {@code ~/<app name>}.
     */
    public static Path defaultLocation(AppConfig config, Path home) {
        Path documents = home.resolve("Documents");
        return (Files.isDirectory(documents) ? documents : home).resolve(config.name());
    }

    /** The default location for the current user. */
    public static Path defaultLocation(AppConfig config) {
        return defaultLocation(config, Path.of(System.getProperty("user.home")));
    }

    /** Creates the workspace folders that don't exist yet. */
    public Workspace ensureCreated() throws IOException {
        for (Path dir : List.of(networks(), results(), resultDetails(), datasets(), logs(), trash())) {
            Files.createDirectories(dir);
        }
        return this;
    }

    public Path root() { return root; }
    public Path networks() { return root.resolve("networks"); }
    public Path results() { return root.resolve("results"); }
    public Path resultDetails() { return results().resolve("details"); }
    public Path datasets() { return root.resolve("datasets"); }
    public Path logs() { return root.resolve("logs"); }
    public Path trash() { return root.resolve("trash"); }

    /**
     * Moves everything to {@code target}, which must not exist yet or be an empty folder. Files are
     * copied first; only after every copy succeeds is the old folder removed. If anything fails,
     * the partial copy is removed and the original stays untouched.
     *
     * @return the workspace at its new location
     */
    public Workspace moveTo(Path target) throws IOException {
        Path dest = target.toAbsolutePath().normalize();
        if (dest.startsWith(root) || root.startsWith(dest)) {
            throw new IOException("The new location can't be inside the current workspace (or contain it).");
        }
        if (Files.exists(dest) && (!Files.isDirectory(dest) || !isEmpty(dest))) {
            throw new IOException("The new location must be an empty folder: " + dest);
        }
        boolean created = !Files.exists(dest);
        try {
            if (Files.exists(root)) copyTree(root, dest);
            else Files.createDirectories(dest);
        } catch (IOException e) {
            if (created) deleteTree(dest);
            else clearDirectory(dest);
            throw e;
        }
        if (Files.exists(root)) deleteTree(root);
        return new Workspace(dest).ensureCreated();
    }

    private static boolean isEmpty(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            return s.findAny().isEmpty();
        }
    }

    private static void copyTree(Path from, Path to) throws IOException {
        Files.walkFileTree(from, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(to.resolve(from.relativize(dir)));
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.copy(file, to.resolve(from.relativize(file)), StandardCopyOption.COPY_ATTRIBUTES);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        try (Stream<Path> s = Files.walk(dir)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }

    private static void clearDirectory(Path dir) throws IOException {
        try (Stream<Path> s = Files.list(dir)) {
            for (Path p : s.toList()) deleteTree(p);
        }
    }
}
