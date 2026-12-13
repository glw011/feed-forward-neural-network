package io.github.glw011.ffnn.engine.optim;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

class SgdTest {
    @Test
    void stepsAgainstTheGradient() {
        double[][] w = {{1.0, 2.0}};
        double[] b = {0.5};
        Optimizers.create(Sgd.ID).update(0, w, b, new double[][] {{0.5, -1.0}}, new double[] {2.0}, 0.1);
        assertThat(w[0][0]).isCloseTo(0.95, within(1e-12));
        assertThat(w[0][1]).isCloseTo(2.1, within(1e-12));
        assertThat(b[0]).isCloseTo(0.3, within(1e-12));
    }
}
