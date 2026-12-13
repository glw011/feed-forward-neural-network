package io.github.glw011.ffnn.data.read;

import static io.github.glw011.ffnn.data.read.IdxFixtures.images;
import static io.github.glw011.ffnn.data.read.IdxFixtures.labels;
import static io.github.glw011.ffnn.data.read.IdxFixtures.write;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.data.DatasetFormatException;
import io.github.glw011.ffnn.data.RawData;

class IdxReaderTest {
    @TempDir Path dir;

    @ParameterizedTest(name = "gzip={0}")
    @ValueSource(booleans = {true, false})
    void readsImagesAndLabelsInEitherOrder(boolean gzip) throws Exception {
        Path img = write(dir, "img", images(3, 2, 2, IdxReader.IMAGES_MAGIC), gzip);
        Path lbl = write(dir, "lbl", labels(new int[] {7, 0, 9}, IdxReader.LABELS_MAGIC), gzip);
        IdxReader reader = new IdxReader();
        assertThat(reader.accepts(List.of(lbl, img))).isTrue();

        RawData data = reader.read(List.of(lbl, img));
        assertThat(data.labels()).containsExactly(7, 0, 9);
        assertThat(data.pixels()).hasNumberOfRows(3);
        assertThat(data.pixels()[1]).containsExactly(4, 5, 6, 7);
        assertThat(data.imageShape().width()).isEqualTo(2);
        assertThat(data.locate(1)).isEqualTo("record 2");
    }

    @Test
    void rejectsCountMismatch() throws Exception {
        Path img = write(dir, "img", images(3, 2, 2, IdxReader.IMAGES_MAGIC), false);
        Path lbl = write(dir, "lbl", labels(new int[] {1, 2}, IdxReader.LABELS_MAGIC), false);
        assertThatThrownBy(() -> new IdxReader().read(List.of(img, lbl)))
                .isInstanceOf(DatasetFormatException.class).hasMessageContaining("3 images but the label file has 2");
    }

    @Test
    void rejectsTruncatedFile() throws Exception {
        byte[] full = images(3, 2, 2, IdxReader.IMAGES_MAGIC);
        Path img = write(dir, "img", Arrays.copyOf(full, full.length - 3), true);
        Path lbl = write(dir, "lbl", labels(new int[] {1, 2, 3}, IdxReader.LABELS_MAGIC), true);
        assertThatThrownBy(() -> new IdxReader().read(List.of(img, lbl)))
                .isInstanceOf(DatasetFormatException.class).hasMessageContaining("ended early");
    }

    @Test
    void doesNotAcceptOtherFiles() throws Exception {
        Path img = write(dir, "img", images(1, 1, 1, 0x1234), false);
        Path lbl = write(dir, "lbl", labels(new int[] {1}, IdxReader.LABELS_MAGIC), false);
        Path empty = write(dir, "empty", new byte[0], false);
        assertThat(new IdxReader().accepts(List.of(img, lbl))).isFalse();
        assertThat(new IdxReader().accepts(List.of(empty, lbl))).isFalse();
        assertThat(new IdxReader().accepts(List.of(lbl))).isFalse();
    }
}
