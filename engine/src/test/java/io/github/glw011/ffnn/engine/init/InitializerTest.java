package io.github.glw011.ffnn.engine.init;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.engine.core.Rng;

class InitializerTest {

    @Test
    void heNormalHasExpectedSpread() {
        assertStats(Initializers.get(HeNormal.ID), 400, 300, Math.sqrt(2.0 / 400));
    }

    @Test
    void xavierNormalHasExpectedSpread() {
        assertStats(Initializers.get(XavierNormal.ID), 400, 300, Math.sqrt(2.0 / 700));
    }

    @Test
    void sameSeedGivesSameWeights() {
        double[][] a = new double[20][30], b = new double[20][30];
        HeNormal.INSTANCE.initialize(a, 30, 20, Rng.create(42));
        HeNormal.INSTANCE.initialize(b, 30, 20, Rng.create(42));
        assertThat(a).isDeepEqualTo(b);
        HeNormal.INSTANCE.initialize(b, 30, 20, Rng.create(43));
        assertThat(a).isNotEqualTo(b);
    }

    private static void assertStats(Initializer init, int fanIn, int fanOut, double expectedStd) {
        double[][] w = new double[fanOut][fanIn];
        init.initialize(w, fanIn, fanOut, Rng.create(7));
        double sum = 0, sumSq = 0;
        int n = fanIn * fanOut;
        for (double[] row : w) for (double v : row) { sum += v; sumSq += v * v; }
        double mean = sum / n;
        double std = Math.sqrt(sumSq / n - mean * mean);
        assertThat(mean).isCloseTo(0.0, within(expectedStd * 0.02));
        assertThat(std).isCloseTo(expectedStd, within(expectedStd * 0.03));
    }
}
