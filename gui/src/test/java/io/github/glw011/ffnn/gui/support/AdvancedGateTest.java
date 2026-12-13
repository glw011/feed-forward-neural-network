package io.github.glw011.ffnn.gui.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JTextField;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.prefs.AppPreferences;
import io.github.glw011.ffnn.app.prefs.MemoryPreferenceStore;

class AdvancedGateTest {
    @Test
    void registeredControlsFollowTheSwitchAndValuesStay() {
        AppPreferences prefs = new AppPreferences(new MemoryPreferenceStore());
        AdvancedGate gate = new AdvancedGate(prefs);
        JTextField seed = gate.register(new JTextField("42"));
        JButton importButton = gate.register(new JButton("Import"));
        List<Boolean> seen = new ArrayList<>();
        Runnable stop = gate.onChange(seen::add);

        assertThat(seed.isVisible()).isFalse();
        assertThat(importButton.isVisible()).isFalse();
        prefs.setAdvancedMode(true);
        assertThat(seed.isVisible()).isTrue();
        assertThat(importButton.isVisible()).isTrue();
        prefs.setAdvancedMode(false);
        assertThat(seed.isVisible()).isFalse();
        assertThat(seed.getText()).isEqualTo("42");
        assertThat(seen).containsExactly(false, true, false);

        stop.run();
        prefs.setAdvancedMode(true);
        assertThat(seen).hasSize(3);
    }

    @Test
    void controlRegisteredWhileOnIsVisible() {
        AppPreferences prefs = new AppPreferences(new MemoryPreferenceStore());
        prefs.setAdvancedMode(true);
        assertThat(new AdvancedGate(prefs).register(new JButton()).isVisible()).isTrue();
    }
}
