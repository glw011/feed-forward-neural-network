package io.github.glw011.ffnn.gui.widgets;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Optional;
import java.util.Properties;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.document.NameValidator;
import io.github.glw011.ffnn.gui.support.Messages;
import io.github.glw011.ffnn.gui.support.TestAccess;

class ValidatedFieldTest {
    @Test
    void validatesAsYouTypeAndShowsTheProblem() {
        ValidatedField f = new ValidatedField(10, NameValidator::problem);
        AtomicInteger changes = new AtomicInteger();
        f.addChangeListener(changes::incrementAndGet);
        f.setText("Good name");
        assertThat(f.isValueValid()).isTrue();
        assertThat(f.message()).isEmpty();
        f.setText("my/net");
        assertThat(f.isValueValid()).isFalse();
        assertThat(f.message()).contains("'/'");
        assertThat(changes.get()).isPositive();
    }

    @Test
    void hintShowsOnlyForValidValues() {
        ValidatedField f = new ValidatedField(10, NameValidator::problem);
        f.setHint(s -> s.equalsIgnoreCase("taken") ? Optional.of("already used") : Optional.empty());
        f.setText("Taken");
        assertThat(f.isValueValid()).isTrue();
        assertThat(f.message()).isEqualTo("already used");
        f.setText("");
        assertThat(f.isValueValid()).isFalse();
        assertThat(f.message()).isNotEqualTo("already used");
    }

    @Test
    void numberHelpers() {
        Properties p = new Properties();
        p.setProperty("validate.range", "{0} must be from {1} to {2}.");
        p.setProperty("validate.whole", "{0} must be a whole number.");
        Messages m = TestAccess.messages(p, "X");
        var epochs = ValidatedField.intRange(m, "Epochs", 1, 100);
        assertThat(epochs.apply("5")).isEmpty();
        assertThat(epochs.apply(" 100 ")).isEmpty();
        assertThat(epochs.apply("0")).contains("Epochs must be from 1 to 100.");
        assertThat(epochs.apply("2.5")).contains("Epochs must be a whole number.");
        assertThat(ValidatedField.parseDecimal("0,05")).isEqualTo(0.05);
    }
}
