package io.github.glw011.ffnn.app.document;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/** Everything that has happened to a network: its training runs, tests, and weight imports, oldest first. */
public final class History {
    private final List<TrainingRun> trainingRuns = new ArrayList<>();
    private final List<TestRecord> tests = new ArrayList<>();
    private final List<WeightsImport> imports = new ArrayList<>();

    public History() {}

    public History(List<TrainingRun> trainingRuns, List<TestRecord> tests) {
        this(trainingRuns, tests, List.of());
    }

    public History(List<TrainingRun> trainingRuns, List<TestRecord> tests, List<WeightsImport> imports) {
        this.trainingRuns.addAll(trainingRuns);
        this.tests.addAll(tests);
        this.imports.addAll(imports);
    }

    public List<TrainingRun> trainingRuns() { return Collections.unmodifiableList(trainingRuns); }
    public List<TestRecord> tests() { return Collections.unmodifiableList(tests); }
    public List<WeightsImport> imports() { return Collections.unmodifiableList(imports); }

    void add(TrainingRun run) { trainingRuns.add(run); }
    void add(TestRecord test) { tests.add(test); }
    void add(WeightsImport entry) { imports.add(entry); }

    public Optional<WeightsImport> latestImport() {
        return imports.isEmpty() ? Optional.empty() : Optional.of(imports.get(imports.size() - 1));
    }

    public Optional<TrainingRun> run(WeightsOrigin origin) {
        if (origin == null) return Optional.empty();
        return trainingRuns.stream()
                .filter(r -> r.runId().equals(origin.runId()) && r.trial() == origin.trial())
                .findFirst();
    }

    public Optional<TestRecord> latestTest() {
        return tests.isEmpty() ? Optional.empty() : Optional.of(tests.get(tests.size() - 1));
    }

    /** The most recent test of the weights from {@code origin} (null origin = imported weights). */
    public Optional<TestRecord> latestTestOf(WeightsOrigin origin) {
        for (int i = tests.size() - 1; i >= 0; i--) {
            if (java.util.Objects.equals(tests.get(i).origin(), origin)) return Optional.of(tests.get(i));
        }
        return Optional.empty();
    }

    public Optional<TestRecord> bestTest() {
        return tests.stream().max(Comparator.comparingDouble(TestRecord::accuracy));
    }

    public History copy() {
        return new History(trainingRuns, tests, imports);
    }
}
