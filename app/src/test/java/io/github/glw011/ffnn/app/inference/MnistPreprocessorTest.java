package io.github.glw011.ffnn.app.inference;

import static io.github.glw011.ffnn.app.inference.MnistPreprocessor.SIZE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;

class MnistPreprocessorTest {
    static final int W = 280, H = 280;

    static double[] canvas() {
        return new double[W * H];
    }

    static void fill(double[] c, int x0, int y0, int w, int h) {
        for (int y = y0; y < y0 + h; y++) for (int x = x0; x < x0 + w; x++) c[y * W + x] = 1;
    }

    static double sum(double[] v) {
        return Arrays.stream(v).sum();
    }

    static double[] centreOfMass(double[] img) {
        double m = 0, cx = 0, cy = 0;
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
            double v = img[y * SIZE + x];
            m += v;
            cx += v * (x + 0.5);
            cy += v * (y + 0.5);
        }
        return new double[] {cx / m, cy / m};
    }

    @Test
    void nothingDrawnGivesAnEmptyPicture() {
        double[] out = MnistPreprocessor.process(canvas(), W, H);
        assertThat(out).hasSize(784);
        assertThat(sum(out)).isZero();
    }

    @Test
    void aSquareAnywhereBecomesA20By20SquareInTheMiddle() {
        double[] c = canvas();
        fill(c, 7, 150, 100, 100); // near the bottom-left corner
        double[] out = MnistPreprocessor.process(c, W, H);
        assertThat(sum(out)).isCloseTo(400, within(1e-9));
        assertThat(out[4 * SIZE + 4]).isEqualTo(1.0);
        assertThat(out[23 * SIZE + 23]).isEqualTo(1.0);
        assertThat(out[3 * SIZE + 4]).isZero();
        assertThat(out[24 * SIZE + 23]).isZero();
    }

    @Test
    void keepsTheShapeOfTallDigits() {
        double[] c = canvas();
        fill(c, 100, 20, 10, 100); // 1 : 10, like a "1"
        double[] out = MnistPreprocessor.process(c, W, H);
        assertThat(sum(out)).isCloseTo(40, within(1e-9)); // 2 × 20
        for (int y = 0; y < SIZE; y++) {
            boolean inBox = y >= 4 && y <= 23;
            assertThat(out[y * SIZE + 13]).isEqualTo(inBox ? 1.0 : 0.0);
            assertThat(out[y * SIZE + 14]).isEqualTo(inBox ? 1.0 : 0.0);
            assertThat(out[y * SIZE + 12]).isZero();
        }
    }

    @Test
    void centresByCentreOfMassNotByBox() {
        double[] c = canvas();
        fill(c, 50, 50, 20, 100); // an "L": a thick upright...
        fill(c, 50, 130, 100, 20); // ...and a foot
        double[] out = MnistPreprocessor.process(c, W, H);
        double[] com = centreOfMass(out);
        assertThat(com[0]).isCloseTo(14, within(0.5));
        assertThat(com[1]).isCloseTo(14, within(0.5));
        // The box itself is off-centre: the upright starts left of where a box-centred digit would.
        int firstColumn = 0;
        while (out[10 * SIZE + firstColumn] == 0) firstColumn++;
        assertThat(firstColumn).isGreaterThan(4);
    }

    @Test
    void edgesAreAntiAliasedGrayAndValuesStayBetween0And1() {
        double[] c = canvas();
        fill(c, 0, 0, 15, 30); // 15 of 30 columns: half-pixel edges after scaling to 20
        fill(c, 29, 0, 1, 30);
        double[] out = MnistPreprocessor.process(c, W, H);
        assertThat(Arrays.stream(out).allMatch(v -> v >= 0 && v <= 1)).isTrue();
        assertThat(Arrays.stream(out).filter(v -> v > 0.05 && v < 0.95).count()).isPositive();
    }

    @Test
    void inkTouchingTheEdgesIsFine() {
        double[] c = canvas();
        fill(c, 0, 0, W, 3); // a line across the very top
        double[] out = MnistPreprocessor.process(c, W, H);
        assertThat(sum(out)).isPositive();
        assertThat(Arrays.stream(out).allMatch(v -> v >= 0 && v <= 1)).isTrue();
    }

    @Test
    void wrongSizeIsRejected() {
        assertThatThrownBy(() -> MnistPreprocessor.process(new double[10], 3, 3)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void inferenceGuessesOnlyWhenSomethingIsDrawn() {
        Network n = Network.create(NetworkStructure.of(784, List.of(8), 10), 1);
        InferenceService s = new InferenceService(n);
        assertThat(s.guess(canvas(), W, H).empty()).isTrue();
        double[] c = canvas();
        fill(c, 100, 100, 30, 80);
        InferenceService.Guess g = s.guess(c, W, H);
        assertThat(g.empty()).isFalse();
        assertThat(g.input()).hasSize(784);
        assertThat(g.prediction().probabilities()).hasSize(10);
        assertThat(sum(g.prediction().probabilities())).isCloseTo(1, within(1e-9));
        assertThatThrownBy(() -> new InferenceService(Network.create(NetworkStructure.of(4, List.of(), 3), 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
