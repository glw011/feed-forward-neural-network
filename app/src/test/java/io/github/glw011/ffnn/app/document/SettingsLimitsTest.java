package io.github.glw011.ffnn.app.document;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class SettingsLimitsTest {
    @Test
    void enforcesUserFacingRanges() {
        assertThat(SettingsLimits.problems(5, 32, 0.1)).isEmpty();
        assertThat(SettingsLimits.problems(1, 1, 1.0)).isEmpty();
        assertThat(SettingsLimits.problems(100, 1000, 0.0001)).isEmpty();
        assertThat(SettingsLimits.problems(0, 1001, 0)).hasSize(3);
        assertThat(SettingsLimits.problems(5, 32, 1.01)).singleElement().asString().contains("Learning rate");
    }
}
