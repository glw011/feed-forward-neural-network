package io.github.glw011.ffnn.app.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.GZIPOutputStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.data.DatasetFormatException;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.data.ImageShape;
import io.github.glw011.ffnn.data.read.IdxReader;
import io.github.glw011.ffnn.data.read.MnistCsvReader;

class DatasetLibraryTest {
    private static final Instant NOW = Instant.parse("2026-12-19T12:00:00Z");

    @TempDir Path tmp;
    Path datasets;
    Path trash;
    Path source;
    DatasetLibrary library;

    @BeforeEach
    void setUp() throws IOException {
        datasets = tmp.resolve("ws/datasets");
        trash = tmp.resolve("ws/trash");
        source = Files.createDirectories(tmp.resolve("source"));
        library = newLibrary();
    }

    private DatasetLibrary newLibrary() {
        return new DatasetLibrary(datasets, trash, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private Path csv(String name, String... lines) throws IOException {
        return Files.writeString(source.resolve(name), String.join("\n", lines) + "\n", StandardCharsets.UTF_8);
    }

    /** Four 2×2 images labelled 0-3. */
    private Path fourByFourCsv() throws IOException {
        return csv("tiny.csv", "label,p1,p2,p3,p4", "0,0,255,0,0", "1,10,20,30,40", "2,1,2,3,4", "3,255,255,255,255");
    }

    @Test
    void listsTheBundledMnistSetsFirst() {
        assertThat(library.list()).extracting(DatasetInfo::id).containsExactly("mnist-training", "mnist-test");
        DatasetInfo test = library.list(DatasetRole.TEST).get(0);
        assertThat(test.bundled()).isTrue();
        assertThat(test.meta().size()).isEqualTo(10_000);
        assertThat(test.meta().inputSize()).isEqualTo(784);
        assertThat(test.meta().classCount()).isEqualTo(10);
        assertThat(test.meta().image()).contains(new ImageShape(28, 28));
    }

    @Test
    void importsCsvIntoItsOwnFolderWithMetadata() throws IOException {
        DatasetInfo info = library.importFiles(List.of(fourByFourCsv()), "My Squares", DatasetRole.TEST, new ImageShape(2, 2));

        assertThat(info.id()).isEqualTo("my-squares");
        assertThat(info.bundled()).isFalse();
        assertThat(info.importedAt()).isEqualTo(NOW);
        assertThat(info.meta().size()).isEqualTo(4);
        assertThat(info.meta().inputSize()).isEqualTo(4);
        assertThat(info.meta().classCount()).isEqualTo(4);
        assertThat(info.meta().image()).contains(new ImageShape(2, 2));
        assertThat(info.meta().source()).isEqualTo("Imported from tiny.csv");

        Path folder = datasets.resolve("my-squares");
        assertThat(folder.resolve("tiny.csv")).hasSameTextualContentAs(source.resolve("tiny.csv"));
        assertThat(Files.readString(folder.resolve("dataset.json")))
                .contains("\"name\": \"My Squares\"", "\"role\": \"TEST\"", "\"format\": \"" + MnistCsvReader.ID + "\"");
        try (Stream<Path> s = Files.list(datasets)) {
            assertThat(s.map(p -> p.getFileName().toString())).containsExactly("my-squares");   // no staging folder left
        }
    }

    @Test
    void importedDatasetsSurviveARestart() throws IOException {
        library.importFiles(List.of(fourByFourCsv()), "My Squares", DatasetRole.TEST, null);
        Files.delete(source.resolve("tiny.csv"));   // the workspace has its own copy

        DatasetLibrary reopened = newLibrary();
        assertThat(reopened.list()).extracting(DatasetInfo::name).containsExactly("MNIST training", "MNIST test", "My Squares");
        assertThat(reopened.list(DatasetRole.TRAINING)).extracting(DatasetInfo::name).doesNotContain("My Squares");
        assertThat(reopened.findByName("my squares")).map(DatasetInfo::id).contains("my-squares");
        assertThat(reopened.find("my-squares").orElseThrow().meta().image()).isEmpty();

        Dataset data = reopened.load("my-squares");
        assertThat(data.size()).isEqualTo(4);
        assertThat(data.label(3)).isEqualTo(3);
        assertThat(data.rawValue(0, 1)).isEqualTo(255);
        assertThat(data.rawValue(1, 3)).isEqualTo(40);
        assertThat(data.meta().role()).isEqualTo(DatasetRole.TEST);
        assertThat(reopened.load("my-squares")).isSameAs(data);   // cached
    }

    @Test
    void importsIdxPairsGzippedOrRaw() throws IOException {
        byte[][] images = {{0, 1, 2, 3, 4, 5}, {(byte) 200, 7, 8, 9, 10, 11}, {1, 1, 1, 1, 1, 1}};
        Path labels = Files.write(source.resolve("labels-idx1-ubyte"), labelFile(new int[] {2, 0, 1}));
        Path imgs = source.resolve("images-idx3-ubyte.gz");
        try (OutputStream out = new GZIPOutputStream(Files.newOutputStream(imgs))) {
            out.write(imageFile(images, 2, 3));
        }

        DatasetLibrary.Prepared prepared = library.prepare(List.of(labels, imgs));   // order doesn't matter
        assertThat(prepared.format().id()).isEqualTo(IdxReader.ID);
        assertThat(prepared.size()).isEqualTo(3);
        assertThat(prepared.inputSize()).isEqualTo(6);
        assertThat(prepared.classCount()).isEqualTo(3);
        assertThat(prepared.suggestedShape()).contains(new ImageShape(3, 2));   // width 3, height 2 from the file

        DatasetInfo info = library.add(prepared, "Tiny IDX", DatasetRole.TRAINING, null);
        assertThat(info.meta().image()).contains(new ImageShape(3, 2));
        assertThat(info.meta().source()).isEqualTo("Imported from labels-idx1-ubyte and images-idx3-ubyte.gz");

        Dataset data = newLibrary().load(info.id());
        assertThat(data.size()).isEqualTo(3);
        assertThat(data.label(0)).isEqualTo(2);
        assertThat(data.rawValue(1, 0)).isEqualTo(200);
    }

    @Test
    void validationErrorsNameTheLine() throws IOException {
        Path bad = csv("bad.csv", "0,1,2,3,4", "1,1,2,3", "2,1,2,3,4");
        assertThatThrownBy(() -> library.prepare(List.of(bad)))
                .isInstanceOf(DatasetFormatException.class).hasMessageContaining("line 2").hasMessageContaining("expected 4 values but found 3");

        Path notNumber = csv("nan.csv", "0,1,2", "1,x,2");
        assertThatThrownBy(() -> library.prepare(List.of(notNumber))).hasMessageContaining("Line 2, column 2");

        Path tooBig = csv("big.csv", "0,1,2", "1,256,2");
        assertThatThrownBy(() -> library.prepare(List.of(tooBig))).hasMessageContaining("Line 2, column 2").hasMessageContaining("0-255");

        Path empty = csv("empty.csv", "label,p1");
        assertThatThrownBy(() -> library.prepare(List.of(empty))).hasMessageContaining("no samples");

        Path text = Files.writeString(source.resolve("notes.txt"), "hello");
        assertThatThrownBy(() -> library.prepare(List.of(text))).hasMessageContaining("supported format");

        assertThatThrownBy(() -> library.prepare(List.of(source.resolve("missing.csv")))).hasMessageContaining("missing.csv");
        assertThat(datasets).doesNotExist();
    }

    @Test
    void idxRecordCountMismatchIsReported() throws IOException {
        Path imgs = Files.write(source.resolve("i.idx"), imageFile(new byte[][] {{1, 2}, {3, 4}}, 1, 2));
        Path labels = Files.write(source.resolve("l.idx"), labelFile(new int[] {1}));
        assertThatThrownBy(() -> library.prepare(List.of(imgs, labels))).hasMessageContaining("2 images").hasMessageContaining("1 labels");
    }

    @Test
    void namesMustBeValidAndDistinct() throws IOException {
        assertThat(library.nameProblem("")).contains("Give your dataset a name.");
        assertThat(library.nameProblem("bad/name")).get().asString().contains("'/'");
        assertThat(library.nameProblem("mnist TEST")).get().asString().contains("MNIST test");
        assertThat(library.nameProblem("MNIST-training")).get().asString().contains("MNIST training");
        assertThat(library.nameProblem("My Squares")).isEmpty();

        library.importFiles(List.of(fourByFourCsv()), "My Squares", DatasetRole.TEST, null);
        assertThat(library.nameProblem("my_squares")).get().asString().contains("already a dataset called \"My Squares\"");
        assertThatThrownBy(() -> library.importFiles(List.of(fourByFourCsv()), "my squares", DatasetRole.TRAINING, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void imageSizeMustMatchTheValuesPerSample() throws IOException {
        DatasetLibrary.Prepared prepared = library.prepare(List.of(fourByFourCsv()));
        assertThat(prepared.suggestedShape()).contains(new ImageShape(2, 2));
        assertThatThrownBy(() -> library.add(prepared, "Wrong", DatasetRole.TEST, new ImageShape(3, 2)))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("6 pixels").hasMessageContaining("4 numbers");
        assertThat(datasets).doesNotExist();

        Path three = csv("three.csv", "0,1,2,3", "1,4,5,6");
        assertThat(library.prepare(List.of(three)).suggestedShape()).isEmpty();
    }

    @Test
    void sameFileNamesInOnePairAreKeptApart() throws IOException {
        Path a = Files.createDirectories(source.resolve("a")).resolve("data");
        Path b = Files.createDirectories(source.resolve("b")).resolve("data");
        Files.write(a, imageFile(new byte[][] {{1, 2}}, 1, 2));
        Files.write(b, labelFile(new int[] {1}));
        DatasetInfo info = library.importFiles(List.of(a, b), "Pair", DatasetRole.TEST, null);
        assertThat(datasets.resolve("pair/data")).exists();
        assertThat(datasets.resolve("pair/2_data")).exists();
        assertThat(newLibrary().load(info.id()).size()).isEqualTo(1);
    }

    @Test
    void removeMovesToTrash() throws IOException {
        library.importFiles(List.of(fourByFourCsv()), "My Squares", DatasetRole.TEST, null);
        library.remove("my-squares");
        assertThat(library.list()).hasSize(2);
        assertThat(trash.resolve("dataset_my-squares_20261219-120000/tiny.csv")).exists();
        assertThatThrownBy(() -> library.remove("mnist-test")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> library.remove("../ws")).isInstanceOf(IOException.class);
        assertThatThrownBy(() -> library.load("../trash")).isInstanceOf(IOException.class);
    }

    @Test
    void damagedFoldersAreSkipped() throws IOException {
        library.importFiles(List.of(fourByFourCsv()), "My Squares", DatasetRole.TEST, null);
        Files.createDirectories(datasets.resolve("junk"));
        Files.writeString(Files.createDirectories(datasets.resolve("broken")).resolve("dataset.json"), "{not json");
        Files.createDirectories(datasets.resolve(".half-imported.tmp"));
        assertThat(newLibrary().list()).extracting(DatasetInfo::id).containsExactly("mnist-training", "mnist-test", "my-squares");
    }

    @Test
    void slugs() {
        assertThat(DatasetLibrary.slug("My Digits 2")).isEqualTo("my-digits-2");
        assertThat(DatasetLibrary.slug("__x__")).isEqualTo("x");
        assertThat(DatasetLibrary.slug("___")).isEqualTo("dataset");
    }

    static byte[] imageFile(byte[][] images, int rows, int cols) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(IdxReader.IMAGES_MAGIC);
        out.writeInt(images.length);
        out.writeInt(rows);
        out.writeInt(cols);
        for (byte[] img : images) out.write(img);
        return bytes.toByteArray();
    }

    static byte[] labelFile(int[] labels) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(IdxReader.LABELS_MAGIC);
        out.writeInt(labels.length);
        for (int l : labels) out.writeByte(l);
        return bytes.toByteArray();
    }
}
