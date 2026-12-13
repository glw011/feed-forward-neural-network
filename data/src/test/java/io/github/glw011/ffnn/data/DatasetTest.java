package io.github.glw011.ffnn.data;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.data.read.DatasetReaders;
import io.github.glw011.ffnn.data.read.IdxFixtures;
import io.github.glw011.ffnn.data.read.IdxReader;
import io.github.glw011.ffnn.data.read.MnistCsvReader;

class DatasetTest {
    @TempDir Path dir;

    private static RawData raw(byte[][] pixels, int... labels) {
        return new RawData(pixels, labels, null, null);
    }

    @Test
    void normalizesAndOneHotEncodes() throws Exception {
        Dataset ds = Dataset.create("t", DatasetRole.TEST, "unit test",
                raw(new byte[][] {{0, (byte) 255, (byte) 51, 0}}, 2), 3, new ImageShape(2, 2));
        double[] in = new double[4];
        ds.copyInput(0, in);
        assertThat(in[1]).isEqualTo(1.0);
        assertThat(in[2]).isCloseTo(0.2, within(1e-12));
        assertThat(ds.target(0)).containsExactly(0, 0, 1);
        assertThat(ds.rawValue(0, 1)).isEqualTo(255);
        assertThat(ds.meta().image()).contains(new ImageShape(2, 2));
        assertThat(ds.meta().classCount()).isEqualTo(3);
    }

    @Test
    void infersClassCountWhenNotGiven() throws Exception {
        Dataset ds = Dataset.create("t", DatasetRole.TRAINING, "s", raw(new byte[][] {{1}, {2}}, 0, 4), null, null);
        assertThat(ds.classCount()).isEqualTo(5);
    }

    @Test
    void validatorListsProblemsWithLocations() {
        RawData bad = new RawData(new byte[][] {{1, 2}, {1}, {1, 2}}, new int[] {0, 1, 12}, null, new int[] {2, 3, 4});
        assertThatThrownBy(() -> Dataset.create("t", DatasetRole.TEST, "s", bad, 10, null))
                .isInstanceOf(DatasetFormatException.class)
                .hasMessageContaining("2 problems")
                .hasMessageContaining("line 3: expected 2 values but found 1")
                .hasMessageContaining("line 4: label 12 is outside 0-9");
    }

    @Test
    void rejectsEmptyDataAndWrongImageShape() {
        assertThatThrownBy(() -> Dataset.create("t", DatasetRole.TEST, "s", raw(new byte[0][]), 10, null))
                .hasMessageContaining("no samples");
        assertThatThrownBy(() -> Dataset.create("t", DatasetRole.TEST, "s", raw(new byte[][] {{1, 2, 3}}, 0), 10,
                new ImageShape(2, 2))).hasMessageContaining("needs 4 values");
    }

    @Test
    void validatorSummarizesLongErrorLists() {
        int n = 15;
        byte[][] px = new byte[n][1];
        int[] labels = new int[n];
        java.util.Arrays.fill(labels, 99);
        assertThatThrownBy(() -> Dataset.create("t", DatasetRole.TEST, "s", raw(px, labels), 10, null))
                .hasMessageContaining("15 problems").hasMessageContaining("and 5 more");
    }

    @Test
    void registryPicksTheRightReader() throws Exception {
        Path csv = Files.writeString(dir.resolve("a.csv"), "1,2\n");
        assertThat(DatasetReaders.forFiles(List.of(csv))).isInstanceOf(MnistCsvReader.class);
        Path img = IdxFixtures.write(dir, "i.gz", IdxFixtures.images(1, 1, 1, IdxReader.IMAGES_MAGIC), true);
        Path lbl = IdxFixtures.write(dir, "l.gz", IdxFixtures.labels(new int[] {1}, IdxReader.LABELS_MAGIC), true);
        assertThat(DatasetReaders.forFiles(List.of(img, lbl))).isInstanceOf(IdxReader.class);
        Path txt = Files.writeString(dir.resolve("a.txt"), "x");
        assertThatThrownBy(() -> DatasetReaders.forFiles(List.of(txt)))
                .isInstanceOf(DatasetFormatException.class).hasMessageContaining("Supported formats");
    }
}
