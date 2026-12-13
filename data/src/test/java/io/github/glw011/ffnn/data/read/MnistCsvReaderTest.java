package io.github.glw011.ffnn.data.read;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.data.DatasetFormatException;
import io.github.glw011.ffnn.data.RawData;

class MnistCsvReaderTest {
    @TempDir Path dir;

    private Path csv(String content) throws Exception {
        return Files.writeString(dir.resolve("data.csv"), content);
    }

    @Test
    void readsLabelsAndValuesSkippingHeaderBomAndBlankLines() throws Exception {
        Path f = csv("﻿label,p1,p2,p3\n5,0,128,255\n\n3,1,2,3.0\n");
        MnistCsvReader reader = new MnistCsvReader();
        assertThat(reader.accepts(List.of(f))).isTrue();
        RawData data = reader.read(List.of(f));
        assertThat(data.labels()).containsExactly(5, 3);
        assertThat(data.pixels()[0][2] & 0xFF).isEqualTo(255);
        assertThat(data.pixels()[1]).containsExactly(1, 2, 3);
        assertThat(data.locate(1)).isEqualTo("line 4");
        assertThat(data.imageShape()).isNull();
    }

    @Test
    void reportsNonNumbersWithLineAndColumn() throws Exception {
        Path f = csv("1,2,3\n1,abc,3\n");
        assertThatThrownBy(() -> new MnistCsvReader().read(List.of(f)))
                .isInstanceOf(DatasetFormatException.class).hasMessage("Line 2, column 2: 'abc' is not a whole number.");
    }

    @Test
    void reportsOutOfRangeValues() throws Exception {
        Path f = csv("1,2,256\n");
        assertThatThrownBy(() -> new MnistCsvReader().read(List.of(f)))
                .hasMessageContaining("Line 1, column 3: 256 is outside the allowed range 0-255");
    }

    @Test
    void acceptsOnlyCsvFiles() throws Exception {
        assertThat(new MnistCsvReader().accepts(List.of(dir.resolve("x.txt")))).isFalse();
    }
}
