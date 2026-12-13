package io.github.glw011.ffnn.gui.digits;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.image.BufferedImage;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.data.DatasetRole;
import io.github.glw011.ffnn.data.ImageShape;
import io.github.glw011.ffnn.data.RawData;
import io.github.glw011.ffnn.engine.eval.Misclassification;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.gui.digits.DigitEntries.Entry;
import io.github.glw011.ffnn.gui.digits.DigitEntries.Filter;

class DigitsTest {
    static final ImageShape SHAPE = new ImageShape(2, 2);

    /** Five 2×2 "pictures" with labels 0, 1, 1, 2, 0. */
    static Dataset data() throws Exception {
        byte[][] px = {{0, (byte) 255, 0, 0}, {0, 0, 0, 0}, {(byte) 128, 0, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, (byte) 255}};
        return Dataset.create("t", DatasetRole.TEST, "unit test", new RawData(px, new int[] {0, 1, 1, 2, 0}, null, null), 3, SHAPE);
    }

    /** Pictures 1 and 3 were wrong: a 1 read as 2, and a 2 read as 0. */
    static TestResult result() {
        return new TestResult(5, new int[] {2, 2, 1}, new int[] {2, 1, 0}, new int[3][3], List.of(
                new Misclassification(1, 1, 2, new double[] {0.1, 0.2, 0.7}),
                new Misclassification(3, 2, 0, new double[] {0.5, 0.3, 0.2})));
    }

    @Test
    void grayscaleDrawsInkOnPaperScaledUp() throws Exception {
        BufferedImage img = new GrayscaleRenderer().render(data(), 0, SHAPE, 3);
        assertThat(img.getWidth()).isEqualTo(6);
        assertThat(img.getHeight()).isEqualTo(6);
        assertThat(img.getRGB(0, 0) & 0xFFFFFF).isEqualTo(0xFFFFFF); // value 0 → white paper
        assertThat(img.getRGB(3, 0) & 0xFFFFFF).isEqualTo(0x000000); // value 255 → black ink, pixel (1,0)
        assertThat(img.getRGB(5, 2) & 0xFFFFFF).isEqualTo(0x000000); // same pixel, other corner of its 3×3 square
        assertThat(img.getRGB(3, 3) & 0xFFFFFF).isEqualTo(0xFFFFFF);

        BufferedImage raw = new GrayscaleRenderer(false).render(data(), 2, SHAPE, 1);
        assertThat(raw.getRGB(0, 0) & 0xFF).isEqualTo(128);
    }

    @Test
    void mistakesFilterByRealAndGuessedDigit() throws Exception {
        DigitEntries e = new DigitEntries(result(), data(), null);
        assertThat(e.mistakeCount()).isEqualTo(2);
        assertThat(e.correctCount()).isEqualTo(3);
        assertThat(e.filter(Filter.MISTAKES)).extracting(Entry::index).containsExactly(1, 3);
        assertThat(e.filter(new Filter(1, null, false))).extracting(Entry::index).containsExactly(1);
        assertThat(e.filter(new Filter(null, 0, false))).extracting(Entry::index).containsExactly(3);
        assertThat(e.filter(new Filter(1, 0, false))).isEmpty();
        assertThat(e.filter(Filter.MISTAKES).get(0).confidence()).isEqualTo(0.7);
    }

    @Test
    void showCorrectIsTheComplementSet() throws Exception {
        DigitEntries e = new DigitEntries(result(), data(), null);
        List<Entry> right = e.filter(new Filter(null, null, true));
        assertThat(right).extracting(Entry::index).containsExactly(0, 2, 4);
        assertThat(right).allMatch(Entry::correct);
        assertThat(e.filter(new Filter(0, null, true))).extracting(Entry::index).containsExactly(0, 4);
        // Without the weights that took the test, there is no confidence for correct pictures.
        assertThat(e.hasCorrectConfidence()).isFalse();
        assertThat(e.withConfidence(right.get(0)).probabilities()).isNull();
    }

    @Test
    void correctPicturesGetConfidenceFromTheSameWeights() throws Exception {
        DigitEntries e = new DigitEntries(result(), data(), i -> new double[] {0.9, 0.05, 0.05});
        Entry first = e.withConfidence(e.filter(new Filter(null, null, true)).get(0));
        assertThat(first.confidence()).isEqualTo(0.9);
    }
}
