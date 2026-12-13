package io.github.glw011.ffnn.app.persist;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;

import io.github.glw011.ffnn.app.document.NameValidator;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.workspace.Workspace;

/** Saves, loads, lists, renames, and deletes networks in the workspace's {@code networks/} folder. */
public final class NetworkRepository {
    public static final String EXTENSION = ".nnet.json";
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    private static final DateTimeFormatter TRASH_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    private final Workspace workspace;
    private final Clock clock;
    /** Test hook: runs after the temporary file is written and before it replaces the real one. */
    Runnable beforeReplace = () -> {};

    public NetworkRepository(Workspace workspace) {
        this(workspace, Clock.systemUTC());
    }

    NetworkRepository(Workspace workspace, Clock clock) {
        this.workspace = workspace;
        this.clock = clock;
    }

    /** The file a network with this name is saved in. */
    public Path fileFor(String name) {
        return workspace.networks().resolve(NameValidator.requireValid(name) + EXTENSION);
    }

    /** The saved network whose name matches ignoring case, if any (FR-24 duplicate check). */
    public Optional<String> findExisting(String name) {
        return list().stream().map(NetworkSummary::name).filter(n -> n.equalsIgnoreCase(name)).findFirst();
    }

    /**
     * Writes the document atomically: a temporary file is written and flushed to disk, then moved over
     * the real file, so a crash can never leave a half-written network (NF-6). Marks the document saved.
     */
    public void save(NetworkDocument doc) throws IOException {
        Files.createDirectories(workspace.networks());
        Path target = fileFor(doc.name());
        Path tmp = target.resolveSibling(target.getFileName() + ".tmp");
        try {
            try (FileChannel channel = FileChannel.open(tmp, StandardOpenOption.CREATE, StandardOpenOption.WRITE,
                    StandardOpenOption.TRUNCATE_EXISTING);
                 Writer writer = java.nio.channels.Channels.newWriter(channel, StandardCharsets.UTF_8)) {
                GSON.toJson(NetworkFileMapper.toFile(doc, clock.instant()), writer);
                writer.flush();
                channel.force(true);
            }
            beforeReplace.run();
            try {
                Files.move(tmp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | RuntimeException e) {
            Files.deleteIfExists(tmp);
            if (e instanceof IOException io) throw new NetworkFileException("Couldn't save \"" + doc.name() + "\": " + io.getMessage(), io);
            throw e;
        }
        doc.markSaved();
    }

    public NetworkDocument load(String name) throws IOException {
        return load(fileFor(name));
    }

    /** Reads a network file. The returned document has no unsaved changes. */
    public NetworkDocument load(Path file) throws IOException {
        JsonObject root;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonElement element = JsonParser.parseReader(reader);
            if (!element.isJsonObject()) throw new JsonParseException("not a JSON object");
            root = element.getAsJsonObject();
        } catch (JsonParseException e) {
            throw new NetworkFileException("\"" + file.getFileName() + "\" isn't a valid network file (it may be damaged).", e);
        }
        checkVersion(root, file);
        try {
            NetworkDocument doc = NetworkFileMapper.fromFile(GSON.fromJson(root, NetworkFile.Root.class));
            doc.markSaved();
            return doc;
        } catch (RuntimeException e) {
            throw new NetworkFileException("\"" + file.getFileName() + "\" couldn't be opened: " + e.getMessage(), e);
        }
    }

    /** Summaries of every saved network, sorted by name. Unreadable files are included with a problem message. */
    public List<NetworkSummary> list() {
        List<NetworkSummary> result = new ArrayList<>();
        if (!Files.isDirectory(workspace.networks())) return result;
        try (Stream<Path> files = Files.list(workspace.networks())) {
            for (Path f : files.filter(p -> p.getFileName().toString().endsWith(EXTENSION)).toList()) {
                result.add(summarize(f));
            }
        } catch (IOException e) {
            return result;
        }
        result.sort(Comparator.comparing(s -> s.name().toLowerCase()));
        return result;
    }

    /** Renames a network: checks the name, moves its file, and updates the document. */
    public void rename(NetworkDocument doc, String newName) throws IOException {
        NameValidator.requireValid(newName);
        Optional<String> clash = findExisting(newName);
        if (clash.isPresent() && !clash.get().equalsIgnoreCase(doc.name())) {
            throw new NetworkFileException("There's already a network called \"" + clash.get() + "\".");
        }
        Path oldFile = fileFor(doc.name());
        doc.rename(newName);
        save(doc);
        if (!oldFile.equals(fileFor(newName)) && Files.exists(oldFile) && !Files.isSameFile(oldFile, fileFor(newName))) {
            Files.delete(oldFile);
        }
    }

    /** Moves a network's file to {@code trash/} (FR-14), adding a time stamp if the name is taken there. */
    public Path delete(String name) throws IOException {
        Path file = fileFor(name);
        if (!Files.exists(file)) throw new NetworkFileException("There's no saved network called \"" + name + "\".");
        Files.createDirectories(workspace.trash());
        Path dest = workspace.trash().resolve(file.getFileName());
        if (Files.exists(dest)) {
            dest = workspace.trash().resolve(name + " (" + TRASH_STAMP.format(clock.instant()) + ")" + EXTENSION);
        }
        return Files.move(file, dest);
    }

    private static void checkVersion(JsonObject root, Path file) throws NetworkFileException {
        if (!root.has("formatVersion")) {
            throw new NetworkFileException("\"" + file.getFileName() + "\" isn't a network file.");
        }
        int version = root.get("formatVersion").getAsInt();
        if (version > NetworkFile.FORMAT_VERSION) {
            throw new NetworkFileException("\"" + file.getFileName() + "\" was saved by a newer version of the app (file format "
                    + version + "). Update the app to open it.");
        }
    }

    /** Reads only the beginning of the file (format version and summary), not the weights. */
    private NetworkSummary summarize(Path file) {
        Instant modified;
        try {
            modified = Files.getLastModifiedTime(file).toInstant();
        } catch (IOException e) {
            modified = null;
        }
        String fallbackName = file.getFileName().toString().replace(EXTENSION, "");
        try (JsonReader reader = new JsonReader(Files.newBufferedReader(file, StandardCharsets.UTF_8))) {
            reader.beginObject();
            Integer version = null;
            while (reader.hasNext()) {
                String field = reader.nextName();
                if (field.equals("formatVersion")) {
                    version = reader.nextInt();
                    if (version > NetworkFile.FORMAT_VERSION) {
                        return broken(fallbackName, file, modified, "Saved by a newer version of the app");
                    }
                } else if (field.equals("summary") && version != null) {
                    NetworkFile.Summary s = GSON.fromJson(reader, NetworkFile.Summary.class);
                    return new NetworkSummary(s.name(), file, s.hiddenLayers(), s.hiddenSizes(), s.structure(),
                            s.status(), s.bestAccuracy(), modified, null);
                } else {
                    reader.skipValue();
                }
            }
            return broken(fallbackName, file, modified, "Not a network file");
        } catch (IOException | RuntimeException e) {
            return broken(fallbackName, file, modified, "The file is damaged");
        }
    }

    private static NetworkSummary broken(String name, Path file, Instant modified, String problem) {
        return new NetworkSummary(name, file, 0, List.of(), "?", "?", null, modified, problem);
    }
}
