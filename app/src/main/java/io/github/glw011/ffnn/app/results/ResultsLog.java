package io.github.glw011.ffnn.app.results;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.experiment.ExperimentResult;
import io.github.glw011.ffnn.app.experiment.TrialResult;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

/**
 * The cumulative results CSVs the student graphs in Excel (SPEC §6.1, FR-60, FR-64, FR-65). One pair of
 * files per test dataset in {@code results/}: {@code <dataset>_trials.csv} (one row per test or
 * unstable trial) and {@code <dataset>_runs.csv} (one row per finished experiment run).
 *
 * <p>Files are only ever appended to. If a file is locked (open in Excel on Windows), the write is
 * retried briefly, then the rows are queued in memory and written, in order, on the next attempt.
 * Thread-safe; a call can block for up to about half a second while retrying.
 */
public final class ResultsLog {
    /** Pauses between retries of a locked file, in milliseconds. */
    static final long[] BACKOFF_MS = {50, 150, 300};

    /** Opens a file for appending; replaceable in tests to simulate a locked file. */
    @FunctionalInterface
    interface Opener {
        OutputStream open(Path file) throws IOException;
    }

    @FunctionalInterface
    interface Sleeper {
        void sleep(long ms) throws InterruptedException;
    }

    private record Pending(String header, String line) {}

    private final Workspace workspace;
    private final BooleanSupplier autoAppend;
    private final CsvWriter csv;
    private final Opener opener;
    private final Sleeper sleeper;
    /** Rows waiting to be written, per base file name ("mnist-test_trials"), in order. */
    private final Map<String, List<Pending>> pending = new LinkedHashMap<>();

    public ResultsLog(Workspace workspace, BooleanSupplier autoAppend) {
        this(workspace, autoAppend, Clock.systemDefaultZone(),
                f -> Files.newOutputStream(f, StandardOpenOption.CREATE, StandardOpenOption.APPEND), Thread::sleep);
    }

    ResultsLog(Workspace workspace, BooleanSupplier autoAppend, Clock clock, Opener opener, Sleeper sleeper) {
        this.workspace = workspace;
        this.autoAppend = autoAppend;
        this.csv = new CsvWriter(clock.getZone());
        this.opener = opener;
        this.sleeper = sleeper;
    }

    // ---- public API -------------------------------------------------------------------------

    /** Appends one trial of an experiment run (completed or unstable) to the trials file. */
    public AppendStatus appendTrial(String networkName, NetworkStructure structure, String testDatasetName,
                                    TrialResult trial) {
        if (!autoAppend.getAsBoolean()) return AppendStatus.OFF;
        return write(base(testDatasetName, "trials"), trialsHeader(structure), trialRow(networkName, structure, testDatasetName, trial));
    }

    /** Appends a test on its own (trial "-", FR-54) to the trials file. */
    public AppendStatus appendTest(String networkName, NetworkStructure structure, TestRecord test) {
        if (!autoAppend.getAsBoolean()) return AppendStatus.OFF;
        return write(base(test.datasetName(), "trials"), trialsHeader(structure), testRow(networkName, structure, test));
    }

    /** Appends the summary row of a finished run. Cancelled runs get no summary row. */
    public AppendStatus appendRun(String networkName, NetworkStructure structure, String testDatasetName,
                                  ExperimentResult result) {
        if (!autoAppend.getAsBoolean()) return AppendStatus.OFF;
        if (result.cancelled() || result.trials().isEmpty()) return AppendStatus.NOTHING;
        return write(base(testDatasetName, "runs"), RUNS_HEADER, runRow(networkName, structure, result));
    }

    /** Tries again to write queued rows (e.g. after the student closes Excel). */
    public synchronized AppendStatus retryPending() {
        if (pending.isEmpty()) return AppendStatus.NOTHING;
        return flush();
    }

    public synchronized int pendingCount() {
        return pending.values().stream().mapToInt(List::size).sum();
    }

    /** The trials file for a dataset, as it would be written now. */
    public Path trialsFile(String testDatasetName, NetworkStructure structure) throws IOException {
        return fileFor(base(testDatasetName, "trials"), trialsHeader(structure));
    }

    /** The runs file for a dataset, as it would be written now. */
    public Path runsFile(String testDatasetName) throws IOException {
        return fileFor(base(testDatasetName, "runs"), RUNS_HEADER);
    }

    // ---- writing ----------------------------------------------------------------------------

    private synchronized AppendStatus write(String base, String header, String line) {
        pending.computeIfAbsent(base, k -> new ArrayList<>()).add(new Pending(header, line));
        return flush();
    }

    /** Writes every queued row, oldest first; stops at the first file that stays locked. */
    private AppendStatus flush() {
        Path blocked = null;
        for (var it = pending.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            try {
                writeWithRetry(e.getKey(), e.getValue());
                it.remove();
            } catch (IOException ex) {
                if (blocked == null) blocked = workspace.results().resolve(e.getKey() + ".csv");
            }
        }
        if (blocked == null) return AppendStatus.WRITTEN;
        return new AppendStatus(AppendStatus.State.QUEUED, "Couldn't add results to \"" + blocked.getFileName()
                + "\". If it's open in Excel or another program, close it. Your results are safe and will be added"
                + " the next time results are saved.");
    }

    private void writeWithRetry(String base, List<Pending> rows) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt <= BACKOFF_MS.length; attempt++) {
            if (attempt > 0) {
                try {
                    sleeper.sleep(BACKOFF_MS[attempt - 1]);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            try {
                writeRows(base, rows);
                return;
            } catch (IOException e) {
                last = e;
            }
        }
        throw last != null ? last : new IOException("interrupted");
    }

    /** Writes rows grouped by header (a header change means a new file), each group in one write. */
    private void writeRows(String base, List<Pending> rows) throws IOException {
        Files.createDirectories(workspace.results());
        int i = 0;
        while (i < rows.size()) {
            String header = rows.get(i).header();
            StringBuilder chunk = new StringBuilder();
            int j = i;
            while (j < rows.size() && rows.get(j).header().equals(header)) chunk.append(rows.get(j++).line()).append(CsvWriter.NEWLINE);
            Path file = fileFor(base, header);
            boolean fresh = !Files.exists(file) || Files.size(file) == 0;
            String text = (fresh ? CsvWriter.BOM + header + CsvWriter.NEWLINE : "") + chunk;
            try (OutputStream out = opener.open(file)) {
                out.write(text.getBytes(StandardCharsets.UTF_8));
            }
            // Drop the rows that were written so a later failure doesn't write them twice.
            rows.subList(i, j).clear();
        }
    }

    /**
     * The file for {@code base} whose header matches. Existing files are never rewritten: if the header
     * differs (e.g. a dataset with a different number of classes), a numbered file is used instead.
     */
    private Path fileFor(String base, String header) throws IOException {
        for (int n = 1; ; n++) {
            Path f = workspace.results().resolve(n == 1 ? base + ".csv" : base + "-" + n + ".csv");
            if (!Files.exists(f) || Files.size(f) == 0) return f;
            try (BufferedReader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) {
                String first = r.readLine();
                if (first != null && first.startsWith(CsvWriter.BOM)) first = first.substring(1);
                if (header.equals(first)) return f;
            }
        }
    }

    /** "MNIST test" → "mnist-test_trials". */
    static String base(String datasetName, String kind) {
        String slug = datasetName.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        return (slug.isEmpty() ? "dataset" : slug) + "_" + kind;
    }

    // ---- rows -------------------------------------------------------------------------------

    private static final List<String> COMMON = List.of("timestamp", "network_name", "hidden_layers", "layer_sizes",
            "total_params", "epochs", "batch_size", "learning_rate", "run_id");

    static String trialsHeader(NetworkStructure s) {
        List<String> h = new ArrayList<>(COMMON);
        h.addAll(List.of("trial", "trials_in_run", "seed", "outcome", "train_seconds", "test_dataset", "test_images",
                "correct", "incorrect", "accuracy_pct"));
        for (int k = 0; k < s.outputSize(); k++) h.add("acc_class_" + k);
        return CsvWriter.line(h);
    }

    static final String RUNS_HEADER;
    static {
        List<String> h = new ArrayList<>(COMMON);
        h.addAll(List.of("trials", "completed_trials", "unstable_trials", "avg_accuracy_pct", "min_accuracy_pct",
                "max_accuracy_pct", "stdev_accuracy_pct", "best_trial", "avg_train_seconds"));
        RUNS_HEADER = CsvWriter.line(h);
    }

    private List<String> common(java.time.Instant when, String name, NetworkStructure s, TrainingSettings settings,
                                String runId) {
        List<String> row = new ArrayList<>();
        row.add(csv.timestamp(when));
        row.add(name);
        row.add(String.valueOf(s.hiddenSizes().size()));
        row.add(s.hiddenSizes().isEmpty() ? "none"
                : s.hiddenSizes().stream().map(String::valueOf).collect(Collectors.joining("|")));
        row.add(String.valueOf(s.parameterCount()));
        row.add(settings == null ? "" : String.valueOf(settings.epochs()));
        row.add(settings == null ? "" : String.valueOf(settings.batchSize()));
        row.add(settings == null ? "" : CsvWriter.plain(settings.learningRate()));
        row.add(runId == null ? "" : runId);
        return row;
    }

    private static void addTestColumns(List<String> row, String datasetName, TestResult r, int classes) {
        row.add(datasetName);
        if (r == null) {
            for (int i = 0; i < 4 + classes; i++) row.add("");
            return;
        }
        row.add(String.valueOf(r.total()));
        row.add(String.valueOf(r.correct()));
        row.add(String.valueOf(r.incorrect()));
        row.add(CsvWriter.pct(r.accuracy()));
        for (int k = 0; k < classes; k++) {
            row.add(k < r.classCount() && r.perClassTotal()[k] > 0 ? CsvWriter.pct(r.classAccuracy(k)) : "");
        }
    }

    private String trialRow(String name, NetworkStructure s, String datasetName, TrialResult t) {
        TrainingRun run = t.run();
        java.time.Instant when = t.test() != null ? t.test().timestamp() : run.startedAt();
        List<String> row = common(when, name, s, run.settings(), run.runId());
        row.add(String.valueOf(run.trial()));
        row.add(String.valueOf(run.trialsInRun()));
        row.add(String.valueOf(run.seed()));
        row.add(t.completed() ? "completed" : "unstable");
        row.add(CsvWriter.fixed2(run.trainSeconds()));
        addTestColumns(row, datasetName, t.test() == null ? null : t.test().result(), s.outputSize());
        return CsvWriter.line(row);
    }

    private String testRow(String name, NetworkStructure s, TestRecord test) {
        List<String> row = common(test.timestamp(), name, s, test.settingsUsed(),
                test.origin() == null ? null : test.origin().runId());
        row.add(test.trialLabel());
        row.add("");
        row.add("");
        row.add("-");
        row.add("");
        addTestColumns(row, test.datasetName(), test.result(), s.outputSize());
        return CsvWriter.line(row);
    }

    private String runRow(String name, NetworkStructure s, ExperimentResult r) {
        TrialResult first = r.trials().get(0);
        java.time.Instant when = r.trials().stream().map(t -> t.test() != null ? t.test().timestamp() : t.run().startedAt())
                .max(java.time.Instant::compareTo).orElseThrow();
        List<String> row = common(when, name, s, first.run().settings(), r.runId());
        row.add(String.valueOf(r.trials().size()));
        row.add(String.valueOf(r.completed().size()));
        row.add(String.valueOf(r.unstable().size()));
        row.add(r.averageAccuracy().map(CsvWriter::pct).orElse(""));
        row.add(r.minAccuracy().map(CsvWriter::pct).orElse(""));
        row.add(r.maxAccuracy().map(CsvWriter::pct).orElse(""));
        row.add(r.stdevAccuracy().map(CsvWriter::pct).orElse(""));
        row.add(r.keptTrial().map(t -> String.valueOf(t.trial())).orElse(""));
        row.add(r.averageTrainSeconds().map(CsvWriter::fixed2).orElse(""));
        return CsvWriter.line(row);
    }
}
