package io.github.glw011.ffnn.app.document;

import java.util.ArrayList;
import java.util.List;

import io.github.glw011.ffnn.engine.train.TrainingSettings;

/** The differences between two sets of training settings, for the "Are you sure?" dialog (FR-48). */
public record SettingsChange(List<FieldChange> changes) {

    /** The settings that can change; {@link #id()} is stable, for looking up translated names. */
    public enum Field {
        EPOCHS("epochs", "Epochs"), BATCH_SIZE("batch", "Batch size"), LEARNING_RATE("learningRate", "Learning rate");

        private final String id;
        private final String label;

        Field(String id, String label) {
            this.id = id;
            this.label = label;
        }

        public String id() { return id; }

        public String label() { return label; }
    }

    /** One changed value, e.g. {@code Epochs: 5 -> 10}. */
    public record FieldChange(Field field, String oldValue, String newValue) {
        @Override
        public String toString() {
            return field.label() + ": " + oldValue + " → " + newValue;
        }
    }

    public SettingsChange {
        changes = List.copyOf(changes);
    }

    public boolean isEmpty() {
        return changes.isEmpty();
    }

    public static SettingsChange between(TrainingSettings before, TrainingSettings after) {
        List<FieldChange> c = new ArrayList<>();
        if (before.epochs() != after.epochs()) {
            c.add(new FieldChange(Field.EPOCHS, String.valueOf(before.epochs()), String.valueOf(after.epochs())));
        }
        if (before.batchSize() != after.batchSize()) {
            c.add(new FieldChange(Field.BATCH_SIZE, String.valueOf(before.batchSize()), String.valueOf(after.batchSize())));
        }
        if (Double.compare(before.learningRate(), after.learningRate()) != 0) {
            c.add(new FieldChange(Field.LEARNING_RATE, format(before.learningRate()), format(after.learningRate())));
        }
        return new SettingsChange(c);
    }

    private static String format(double v) {
        return java.math.BigDecimal.valueOf(v).stripTrailingZeros().toPlainString();
    }
}
