package io.github.glw011.ffnn.app.data;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.ref.SoftReference;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

import io.github.glw011.ffnn.app.document.NameValidator;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.data.BundledDatasets;
import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.data.DatasetFormatException;
import io.github.glw011.ffnn.data.DatasetMeta;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.data.ImageShape;
import io.github.glw011.ffnn.data.RawData;
import io.github.glw011.ffnn.data.read.DatasetReader;
import io.github.glw011.ffnn.data.read.DatasetReaders;

/**
 * The datasets the student can use: the bundled MNIST sets plus any imported into {@code workspace/datasets/}
 * (FR-93, FR-94). Each imported dataset lives in its own folder holding copies of the original file(s) and a
 * {@code dataset.json} with its metadata, so it can be listed without reading the samples:
 * <pre>
 * datasets/&lt;id&gt;/dataset.json
 *                 &lt;original file names&gt;
 * </pre>
 * Importing is two steps so a screen can show what's in the files before the student names them:
 * {@link #prepare} reads and checks the files, then {@link #add} copies them in. Loaded datasets are cached
 * (softly, so memory can be reclaimed). Thread-safe; reading and importing can be slow, so call off the UI thread.
 */
public final class DatasetLibrary {
    public static final String MNIST_TRAINING_ID = "mnist-training";
    public static final String MNIST_TEST_ID = "mnist-test";
    static final String META_FILE = "dataset.json";
    static final int META_VERSION = 1;

    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().setPrettyPrinting().create();
    private static final DateTimeFormatter TRASH_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss").withZone(ZoneOffset.UTC);

    private static final DatasetInfo MNIST_TRAINING = new DatasetInfo(MNIST_TRAINING_ID,
            new DatasetMeta(BundledDatasets.MNIST_TRAINING_NAME, DatasetRole.TRAINING, BundledDatasets.MNIST_TRAINING_SIZE,
                    BundledDatasets.MNIST_SHAPE.pixelCount(), BundledDatasets.MNIST_CLASSES, BundledDatasets.MNIST_SHAPE,
                    BundledDatasets.MNIST_SOURCE), true, null);
    private static final DatasetInfo MNIST_TEST = new DatasetInfo(MNIST_TEST_ID,
            new DatasetMeta(BundledDatasets.MNIST_TEST_NAME, DatasetRole.TEST, BundledDatasets.MNIST_TEST_SIZE,
                    BundledDatasets.MNIST_SHAPE.pixelCount(), BundledDatasets.MNIST_CLASSES, BundledDatasets.MNIST_SHAPE,
                    BundledDatasets.MNIST_SOURCE), true, null);

    /** The {@code dataset.json} format. Add fields only; never rename or remove them. */
    record MetaFile(int formatVersion, String id, String name, String role, String format, List<String> files,
                    int size, int inputSize, int classCount, Integer imageWidth, Integer imageHeight, String source,
                    String importedAt) {}

    /**
     * Files that have been read and checked, ready to {@link #add}.
     *
     * @param files     the original files
     * @param format    the format they were read as
     * @param fileShape image size recorded in the files (IDX does, CSV doesn't), or null
     */
    public record Prepared(List<Path> files, DatasetReader format, RawData data, ImageShape fileShape) {
        public Prepared {
            files = List.copyOf(files);
        }

        public int size() { return data.labels().length; }
        public int inputSize() { return data.pixels()[0].length; }

        /** Number of classes: the largest label + 1 (at least 2). */
        public int classCount() {
            int max = 0;
            for (int l : data.labels()) max = Math.max(max, l);
            return Math.max(2, max + 1);
        }

        /**
         * An image size to suggest: the one in the files, else a square if the number of values is a perfect
         * square (e.g. 784 → 28 × 28), else none.
         */
        public Optional<ImageShape> suggestedShape() {
            if (fileShape != null) return Optional.of(fileShape);
            int side = (int) Math.round(Math.sqrt(inputSize()));
            return side * side == inputSize() ? Optional.of(new ImageShape(side, side)) : Optional.empty();
        }
    }

    private final Path dir;
    private final Path trash;
    private final Clock clock;
    private final Map<String, SoftReference<Dataset>> cache = new ConcurrentHashMap<>();

    public DatasetLibrary(Workspace workspace) {
        this(workspace.datasets(), workspace.trash(), Clock.systemUTC());
    }

    DatasetLibrary(Path dir, Path trash, Clock clock) {
        this.dir = Objects.requireNonNull(dir);
        this.trash = Objects.requireNonNull(trash);
        this.clock = Objects.requireNonNull(clock);
    }

    // ---------------------------------------------------------------------------------------------- listing

    /** Every dataset: the bundled ones first, then imported ones by name. Damaged folders are left out. */
    public List<DatasetInfo> list() {
        List<DatasetInfo> all = new ArrayList<>(List.of(MNIST_TRAINING, MNIST_TEST));
        all.addAll(imported());
        return all;
    }

    /** The datasets with this role, bundled first. */
    public List<DatasetInfo> list(DatasetRole role) {
        return list().stream().filter(d -> d.role() == role).toList();
    }

    public Optional<DatasetInfo> find(String id) {
        return list().stream().filter(d -> d.id().equals(id)).findFirst();
    }

    /** The dataset with this name (ignoring case), e.g. to look up the test set a history entry names. */
    public Optional<DatasetInfo> findByName(String name) {
        return list().stream().filter(d -> d.name().equalsIgnoreCase(name)).findFirst();
    }

    private List<DatasetInfo> imported() {
        if (!Files.isDirectory(dir)) return List.of();
        List<DatasetInfo> found = new ArrayList<>();
        try (DirectoryStream<Path> folders = Files.newDirectoryStream(dir, Files::isDirectory)) {
            for (Path folder : folders) {
                if (folder.getFileName().toString().startsWith(".")) continue;   // an import in progress
                try {
                    found.add(toInfo(readMeta(folder), folder.getFileName().toString()));
                } catch (IOException | RuntimeException e) {
                    // damaged or not a dataset folder: skip it, but leave it alone
                }
            }
        } catch (IOException e) {
            return List.of();
        }
        found.sort(Comparator.comparing(DatasetInfo::name, String.CASE_INSENSITIVE_ORDER));
        return found;
    }

    // ---------------------------------------------------------------------------------------------- loading

    /** Loads the samples (slow the first time; cached after). */
    public Dataset load(String id) throws IOException {
        if (id.equals(MNIST_TRAINING_ID)) return BundledDatasets.mnistTraining();
        if (id.equals(MNIST_TEST_ID)) return BundledDatasets.mnistTest();
        SoftReference<Dataset> ref = cache.get(id);
        Dataset cached = ref != null ? ref.get() : null;
        if (cached != null) return cached;

        Path folder = folderFor(id);
        MetaFile meta = readMeta(folder);
        DatasetReader reader = DatasetReaders.byId(meta.format()).orElseThrow(() -> new DatasetFormatException(
                "The dataset \"" + meta.name() + "\" uses a file format this version of the app can't read."));
        List<Path> files = new ArrayList<>();
        for (String f : meta.files()) files.add(folder.resolve(f));
        Dataset dataset = Dataset.create(meta.name(), DatasetRole.valueOf(meta.role()), meta.source(), reader.read(files),
                meta.classCount(), shapeOf(meta));
        cache.put(id, new SoftReference<>(dataset));
        return dataset;
    }

    public Dataset load(DatasetInfo info) throws IOException {
        return load(info.id());
    }

    // ---------------------------------------------------------------------------------------------- importing

    /**
     * Reads and checks the files. A single {@code .csv} file is read as MNIST-style CSV; two IDX files
     * (images and labels, gz or raw) as IDX.
     *
     * @throws DatasetFormatException saying what is wrong, with the line or record number
     */
    public Prepared prepare(List<Path> files) throws IOException {
        if (files.isEmpty()) throw new DatasetFormatException("Choose the file(s) to import.");
        for (Path f : files) {
            if (!Files.isRegularFile(f)) throw new DatasetFormatException("\"" + f.getFileName() + "\" isn't a file that can be read.");
        }
        DatasetReader reader = DatasetReaders.forFiles(files);
        RawData raw = reader.read(files);
        Dataset.create("check", DatasetRole.TRAINING, "check", raw, null, null);   // validates (FR-94)
        return new Prepared(files, reader, raw, raw.imageShape());
    }

    /** Why {@code name} can't be used for a new dataset, or empty if it can. */
    public Optional<String> nameProblem(String name) {
        Optional<String> p = NameValidator.problem(name, "dataset");
        if (p.isPresent()) return p;
        String slug = slug(name);
        for (DatasetInfo d : list()) {
            if (slug(d.name()).equals(slug) || d.id().equals(slug)) {
                return Optional.of("There is already a dataset called \"" + d.name() + "\". Pick a different name.");
            }
        }
        return Optional.empty();
    }

    /**
     * Copies prepared files into the workspace and records their metadata.
     *
     * @param shape image width × height, or null to use the one in the files (if any); must match the
     *              number of values per sample
     * @throws IllegalArgumentException if the name can't be used ({@link #nameProblem}) or the shape doesn't fit
     * @throws IOException if the files can't be copied; nothing is left behind
     */
    public synchronized DatasetInfo add(Prepared prepared, String name, DatasetRole role, ImageShape shape) throws IOException {
        Objects.requireNonNull(role, "role");
        nameProblem(name).ifPresent(p -> { throw new IllegalArgumentException(p); });
        ImageShape finalShape = shape != null ? shape : prepared.fileShape();
        if (finalShape != null && finalShape.pixelCount() != prepared.inputSize()) {
            throw new IllegalArgumentException("A " + finalShape.width() + " × " + finalShape.height() + " picture has "
                    + finalShape.pixelCount() + " pixels, but each example has " + prepared.inputSize() + " numbers.");
        }
        String id = slug(name);
        String source = "Imported from " + String.join(" and ",
                prepared.files().stream().map(f -> f.getFileName().toString()).toList());
        Dataset dataset;
        try {
            dataset = Dataset.create(name, role, source, prepared.data(), null, finalShape);
        } catch (DatasetFormatException e) {
            throw new IllegalArgumentException(e.getMessage(), e);
        }

        Files.createDirectories(dir);
        Path target = dir.resolve(id);
        Path staging = dir.resolve("." + id + "." + UUID.randomUUID() + ".tmp");
        Instant now = clock.instant();
        try {
            Files.createDirectory(staging);
            List<String> names = new ArrayList<>();
            Set<String> used = new HashSet<>(Set.of(META_FILE.toLowerCase(Locale.ROOT)));
            for (Path f : prepared.files()) {
                String fileName = f.getFileName().toString();
                for (int n = 2; !used.add(fileName.toLowerCase(Locale.ROOT)); n++) fileName = n + "_" + f.getFileName();
                Files.copy(f, staging.resolve(fileName));
                names.add(fileName);
            }
            DatasetMeta m = dataset.meta();
            MetaFile meta = new MetaFile(META_VERSION, id, name, role.name(), prepared.format().id(), names, m.size(),
                    m.inputSize(), m.classCount(), finalShape != null ? finalShape.width() : null,
                    finalShape != null ? finalShape.height() : null, source, now.toString());
            try (Writer w = Files.newBufferedWriter(staging.resolve(META_FILE), StandardCharsets.UTF_8)) {
                GSON.toJson(meta, w);
            }
            if (Files.exists(target)) throw new IOException("The folder " + target.getFileName() + " already exists.");
            try {
                Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(staging, target);
            }
            cache.put(id, new SoftReference<>(dataset));
            return toInfo(meta, id);
        } finally {
            deleteTree(staging);
        }
    }

    /** {@link #prepare} then {@link #add} in one step. */
    public DatasetInfo importFiles(List<Path> files, String name, DatasetRole role, ImageShape shape) throws IOException {
        nameProblem(name).ifPresent(p -> { throw new IllegalArgumentException(p); });
        return add(prepare(files), name, role, shape);
    }

    /**
     * Moves an imported dataset to the workspace's {@code trash/} folder (it can be recovered from there).
     *
     * @throws IllegalArgumentException for bundled data
     */
    public synchronized void remove(String id) throws IOException {
        if (id.equals(MNIST_TRAINING_ID) || id.equals(MNIST_TEST_ID)) {
            throw new IllegalArgumentException("The bundled MNIST data can't be removed.");
        }
        Path folder = folderFor(id);
        if (!Files.isDirectory(folder)) throw new IOException("There is no dataset \"" + id + "\".");
        Files.createDirectories(trash);
        Files.move(folder, trash.resolve("dataset_" + id + "_" + TRASH_STAMP.format(clock.instant())));
        cache.remove(id);
    }

    // ---------------------------------------------------------------------------------------------- helpers

    /** "My Digits 2" → "my-digits-2". Used as the folder name and to keep names distinct. */
    static String slug(String name) {
        String s = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return s.isEmpty() ? "dataset" : s;
    }

    private Path folderFor(String id) throws IOException {
        Path folder = dir.resolve(id).normalize();
        if (!folder.getParent().equals(dir.normalize()) || id.startsWith(".")) {
            throw new IOException("\"" + id + "\" isn't a dataset id.");
        }
        return folder;
    }

    private static MetaFile readMeta(Path folder) throws IOException {
        Path file = folder.resolve(META_FILE);
        MetaFile meta;
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            meta = GSON.fromJson(r, MetaFile.class);
        } catch (JsonParseException e) {
            throw new DatasetFormatException("The dataset details in " + folder.getFileName() + " are damaged.");
        }
        if (meta == null || meta.name() == null || meta.role() == null || meta.format() == null || meta.files() == null) {
            throw new DatasetFormatException("The dataset details in " + folder.getFileName() + " are incomplete.");
        }
        if (meta.formatVersion() > META_VERSION) {
            throw new DatasetFormatException("The dataset in " + folder.getFileName() + " was imported by a newer version of the app.");
        }
        return meta;
    }

    private static DatasetInfo toInfo(MetaFile m, String id) {
        DatasetMeta meta = new DatasetMeta(m.name(), DatasetRole.valueOf(m.role()), m.size(), m.inputSize(), m.classCount(),
                shapeOf(m), m.source() != null ? m.source() : "");
        return new DatasetInfo(id, meta, false, m.importedAt() != null ? Instant.parse(m.importedAt()) : null);
    }

    private static ImageShape shapeOf(MetaFile m) {
        return m.imageWidth() != null && m.imageHeight() != null ? new ImageShape(m.imageWidth(), m.imageHeight()) : null;
    }

    private static void deleteTree(Path path) throws IOException {
        if (!Files.exists(path)) return;
        try (Stream<Path> s = Files.walk(path)) {
            for (Path p : s.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(p);
        }
    }
}
