package io.github.glw011.ffnn.gui.widgets;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.gui.support.Messages;

/** The three training-settings fields with FR-23 validation, shared by New Network and the settings editor. */
public final class SettingsFields {
    private final ValidatedField epochs;
    private final ValidatedField batch;
    private final ValidatedField learningRate;

    public SettingsFields(Messages m) {
        epochs = new ValidatedField(6, ValidatedField.intRange(m, m.get("settings.epochs"), SettingsLimits.MIN_EPOCHS, SettingsLimits.MAX_EPOCHS));
        batch = new ValidatedField(6, ValidatedField.intRange(m, m.get("settings.batch"), SettingsLimits.MIN_BATCH, SettingsLimits.MAX_BATCH));
        learningRate = new ValidatedField(6, s -> {
            try {
                double v = ValidatedField.parseDecimal(s);
                return v > 0 && v <= SettingsLimits.MAX_LEARNING_RATE ? Optional.empty()
                        : Optional.of(m.get("validate.learningRate", SettingsLimits.MAX_LEARNING_RATE));
            } catch (NumberFormatException e) {
                return Optional.of(m.get("validate.number", m.get("settings.learningRate")));
            }
        });
        epochs.field().setToolTipText(m.get("settings.epochs.tip"));
        batch.field().setToolTipText(m.get("settings.batch.tip"));
        learningRate.field().setToolTipText(m.get("settings.learningRate.tip"));
    }

    public ValidatedField epochs() { return epochs; }

    public ValidatedField batch() { return batch; }

    public ValidatedField learningRate() { return learningRate; }

    private List<ValidatedField> all() {
        return List.of(epochs, batch, learningRate);
    }

    public void set(TrainingSettings s) {
        epochs.setText(String.valueOf(s.epochs()));
        batch.setText(String.valueOf(s.batchSize()));
        learningRate.setText(BigDecimal.valueOf(s.learningRate()).stripTrailingZeros().toPlainString());
    }

    public boolean isValid() {
        return all().stream().allMatch(ValidatedField::isValueValid);
    }

    /** The settings typed in; only call when {@link #isValid()}. */
    public TrainingSettings value() {
        return new TrainingSettings(Integer.parseInt(epochs.text().trim()), Integer.parseInt(batch.text().trim()),
                ValidatedField.parseDecimal(learningRate.text()));
    }

    public void setEditable(boolean editable) {
        for (ValidatedField f : all()) f.setEditable(editable);
    }

    public void addChangeListener(Runnable listener) {
        for (ValidatedField f : all()) f.addChangeListener(listener);
    }
}
