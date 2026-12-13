package io.github.glw011.ffnn.app.results;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.document.EpochRecord;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.document.WeightsOrigin;
import io.github.glw011.ffnn.app.experiment.ExperimentResult;
import io.github.glw011.ffnn.app.experiment.TrialResult;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.engine.eval.Misclassification;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

class ResultsLogTest {
    static final NetworkStructure TWO_LAYERS = NetworkStructure.of(4, List.of(3, 3), 3);
    static final NetworkStructure NO_HIDDEN = NetworkStructure.of(4, List.of(), 3);
    static final TrainingSettings SETTINGS = new TrainingSettings(5, 32, 0.1);
    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-13T15:00:00Z"), ZoneOffset.UTC);
    static final String DATASET = "MNIST test";

    @TempDir Path dir;
    Workspace workspace;
    final AtomicBoolean auto = new AtomicBoolean(true);
    final List<Long> sleeps = new ArrayList<>();
    /** How many more opens should fail as if the file were locked. */
    final AtomicInteger locked = new AtomicInteger();
    ResultsLog log;

    @BeforeEach
    void setUp() throws IOException {
        workspace = new Workspace(dir).ensureCreated();
        log = new ResultsLog(workspace, auto::get, CLOCK, file -> {
            if (locked.get() > 0) {
                locked.decrementAndGet();
                throw new java.nio.file.FileSystemException(file.toString(), null, "The process cannot access the file");
            }
            return Files.newOutputStream(file, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        }, sleeps::add);
    }

    /** 10 images over 3 classes (4, 3, 3); {@code wrongPerClass} wrong in each class. */
    static TestResult result(int... wrongPerClass) {
        int[] totals = {4, 3, 3};
        int[] correct = new int[3];
        int[][] confusion = new int[3][3];
        List<Misclassification> wrong = new ArrayList<>();
        int index = 0;
        for (int k = 0; k < 3; k++) {
            correct[k] = totals[k] - wrongPerClass[k];
            confusion[k][k] = correct[k];
            confusion[k][(k + 1) % 3] = wrongPerClass[k];
            for (int i = 0; i < wrongPerClass[k]; i++) wrong.add(new Misclassification(index++, k, (k + 1) % 3, new double[] {0.2, 0.3, 0.5}));
        }
        return new TestResult(10, totals, correct, confusion, wrong);
    }

    static TrialResult completed(String runId, int trial, int trials, long seed, double seconds, int minute, int... wrong) {
        TrainingRun run = new TrainingRun(runId, trial, trials, seed, SETTINGS, Instant.parse("2026-12-13T14:00:00Z"),
                seconds, List.of(new EpochRecord(1, 0.5, 0.8, 0.8, seconds)), TrainingRun.Outcome.COMPLETED);
        TestRecord test = new TestRecord(Instant.parse("2026-12-13T14:%02d:00Z".formatted(minute)), DATASET,
                run.origin(), trial, SETTINGS, result(wrong));
        return new TrialResult(run, test);
    }

    static TrialResult unstable(String runId, int trial, int trials, long seed) {
        TrainingRun run = new TrainingRun(runId, trial, trials, seed, SETTINGS, Instant.parse("2026-12-13T14:05:00Z"),
                0.75, List.of(), TrainingRun.Outcome.UNSTABLE);
        return new TrialResult(run, null);
    }

    /** Writes the golden scenario: a 3-trial run with one unstable trial, a test on its own, and a 1-trial run. */
    void writeScenario() {
        TrialResult t1 = completed("20261213-140000", 1, 3, 100, 12.345, 1, 1, 0, 1);
        TrialResult t2 = unstable("20261213-140000", 2, 3, 101);
        TrialResult t3 = completed("20261213-140000", 3, 3, 102, 11.5, 7, 0, 1, 0);
        for (TrialResult t : List.of(t1, t2, t3)) {
            assertThat(log.appendTrial("Deep, \"wide\" net", TWO_LAYERS, DATASET, t).state()).isEqualTo(AppendStatus.State.WRITTEN);
        }
        ExperimentResult run = new ExperimentResult("20261213-140000", 100, 3, List.of(t1, t2, t3), false, null);
        assertThat(log.appendRun("Deep, \"wide\" net", TWO_LAYERS, DATASET, run).state()).isEqualTo(AppendStatus.State.WRITTEN);

        TestRecord alone = new TestRecord(Instant.parse("2026-12-13T14:30:00Z"), DATASET,
                new WeightsOrigin("20261213-140000", 3), null, SETTINGS, result(0, 0, 0));
        log.appendTest("Deep, \"wide\" net", TWO_LAYERS, alone);

        TrialResult single = completed("20261213-150000", 1, 1, 7, 3.0, 50, 2, 2, 2);
        log.appendTrial("Flat", NO_HIDDEN, DATASET, single);
        log.appendRun("Flat", NO_HIDDEN, DATASET, new ExperimentResult("20261213-150000", 7, 1, List.of(single), false, null));
    }

    static String golden(String name) throws IOException {
        try (InputStream in = ResultsLogTest.class.getResourceAsStream(name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n").replace("\n", "\r\n");
        }
    }

    @Test
    void matchesGoldenFiles() throws IOException {
        writeScenario();
        Path trials = workspace.results().resolve("mnist-test_trials.csv");
        Path runs = workspace.results().resolve("mnist-test_runs.csv");
        String trialsText = Files.readString(trials, StandardCharsets.UTF_8);
        String runsText = Files.readString(runs, StandardCharsets.UTF_8);
        if (System.getenv("UPDATE_GOLDEN") != null) { // regenerate: UPDATE_GOLDEN=<resources dir> ./gradlew :app:test
            Path out = Path.of(System.getenv("UPDATE_GOLDEN"));
            Files.writeString(out.resolve("golden_trials.csv"), trialsText.replace("\r\n", "\n").substring(1));
            Files.writeString(out.resolve("golden_runs.csv"), runsText.replace("\r\n", "\n").substring(1));
        }
        assertThat(trialsText).startsWith(CsvWriter.BOM).isEqualTo(CsvWriter.BOM + golden("golden_trials.csv"));
        assertThat(runsText).startsWith(CsvWriter.BOM).isEqualTo(CsvWriter.BOM + golden("golden_runs.csv"));
        assertThat(log.trialsFile(DATASET, TWO_LAYERS)).isEqualTo(trials);
        assertThat(log.runsFile(DATASET)).isEqualTo(runs);
    }

    @Test
    void appendsNeverRewriteExistingRows() throws IOException {
        writeScenario();
        Path trials = workspace.results().resolve("mnist-test_trials.csv");
        byte[] before = Files.readAllBytes(trials);
        log.appendTrial("Later", TWO_LAYERS, DATASET, completed("20261213-160000", 1, 1, 9, 1, 59, 0, 0, 0));
        byte[] after = Files.readAllBytes(trials);
        assertThat(after.length).isGreaterThan(before.length);
        assertThat(java.util.Arrays.copyOf(after, before.length)).isEqualTo(before);
        assertThat(new String(after, StandardCharsets.UTF_8).split("\r\n")).hasSize(7);
        assertThat(new String(after, StandardCharsets.UTF_8)).containsOnlyOnce("timestamp,");
    }

    @Test
    void differentHeaderGoesToANewFileInsteadOfRewriting() throws IOException {
        writeScenario();
        NetworkStructure fiveClasses = NetworkStructure.of(4, List.of(3), 5);
        TestResult r = new TestResult(5, new int[] {1, 1, 1, 1, 1}, new int[] {1, 1, 1, 1, 1},
                new int[][] {{1, 0, 0, 0, 0}, {0, 1, 0, 0, 0}, {0, 0, 1, 0, 0}, {0, 0, 0, 1, 0}, {0, 0, 0, 0, 1}}, List.of());
        log.appendTest("Five", fiveClasses, new TestRecord(Instant.EPOCH, DATASET, null, null, null, r));
        Path second = workspace.results().resolve("mnist-test_trials-2.csv");
        assertThat(second).exists();
        assertThat(Files.readString(second)).contains("acc_class_4").contains(",Five,1,3,35,,,,,-,,,-,,MNIST test,");
        assertThat(log.trialsFile(DATASET, fiveClasses)).isEqualTo(second);
        assertThat(log.trialsFile(DATASET, TWO_LAYERS).getFileName().toString()).isEqualTo("mnist-test_trials.csv");
    }

    @Test
    void lockedFileRetriesThenSucceeds() throws IOException {
        locked.set(2);
        AppendStatus s = log.appendTrial("Net", TWO_LAYERS, DATASET, completed("r", 1, 1, 1, 1, 1, 0, 0, 0));
        assertThat(s.state()).isEqualTo(AppendStatus.State.WRITTEN);
        assertThat(sleeps).containsExactly(50L, 150L);
        assertThat(Files.readString(workspace.results().resolve("mnist-test_trials.csv")).split("\r\n")).hasSize(2);
    }

    @Test
    void lockedFileQueuesRowsAndWritesThemLaterInOrder() throws IOException {
        locked.set(Integer.MAX_VALUE);
        AppendStatus s = log.appendTrial("Net", TWO_LAYERS, DATASET, completed("r", 1, 2, 1, 1, 1, 0, 0, 0));
        assertThat(s.state()).isEqualTo(AppendStatus.State.QUEUED);
        assertThat(s.message()).contains("mnist-test_trials.csv").contains("close it").contains("safe");
        assertThat(log.appendTrial("Net", TWO_LAYERS, DATASET, completed("r", 2, 2, 2, 1, 2, 0, 0, 0)).state())
                .isEqualTo(AppendStatus.State.QUEUED);
        assertThat(log.pendingCount()).isEqualTo(2);
        assertThat(workspace.results().resolve("mnist-test_trials.csv")).doesNotExist();

        locked.set(0);
        assertThat(log.retryPending().state()).isEqualTo(AppendStatus.State.WRITTEN);
        assertThat(log.pendingCount()).isZero();
        String[] lines = Files.readString(workspace.results().resolve("mnist-test_trials.csv")).split("\r\n");
        assertThat(lines).hasSize(3);
        assertThat(lines[1]).contains(",r,1,2,1,completed,");
        assertThat(lines[2]).contains(",r,2,2,2,completed,");
        assertThat(log.retryPending().state()).isEqualTo(AppendStatus.State.NOTHING);
    }

    @Test
    void queuedRowsAreWrittenByTheNextAppend() throws IOException {
        locked.set(Integer.MAX_VALUE);
        log.appendTrial("Net", TWO_LAYERS, DATASET, completed("r", 1, 2, 1, 1, 1, 0, 0, 0));
        locked.set(0);
        assertThat(log.appendTrial("Net", TWO_LAYERS, DATASET, completed("r", 2, 2, 2, 1, 2, 0, 0, 0)).state())
                .isEqualTo(AppendStatus.State.WRITTEN);
        String[] lines = Files.readString(workspace.results().resolve("mnist-test_trials.csv")).split("\r\n");
        assertThat(lines).hasSize(3);
        assertThat(lines[1]).contains(",r,1,2,1,");
    }

    @Test
    void autoAppendOffWritesNothing() {
        auto.set(false);
        assertThat(log.appendTrial("Net", TWO_LAYERS, DATASET, completed("r", 1, 1, 1, 1, 1, 0, 0, 0)).state())
                .isEqualTo(AppendStatus.State.OFF);
        assertThat(workspace.results().resolve("mnist-test_trials.csv")).doesNotExist();
    }

    @Test
    void cancelledRunGetsNoSummaryRow() {
        TrialResult t = completed("r", 1, 3, 1, 1, 1, 0, 0, 0);
        ExperimentResult cancelled = new ExperimentResult("r", 1, 3, List.of(t), true, null);
        assertThat(log.appendRun("Net", TWO_LAYERS, DATASET, cancelled).state()).isEqualTo(AppendStatus.State.NOTHING);
        assertThat(workspace.results().resolve("mnist-test_runs.csv")).doesNotExist();
    }

    @Test
    void allUnstableRunHasEmptyStatistics() throws IOException {
        ExperimentResult r = new ExperimentResult("r", 1, 2, List.of(unstable("r", 1, 2, 1), unstable("r", 2, 2, 2)), false, null);
        log.appendRun("Deep", TWO_LAYERS, DATASET, r);
        String row = Files.readString(workspace.results().resolve("mnist-test_runs.csv")).split("\r\n")[1];
        assertThat(row).endsWith(",r,2,0,2,,,,,,");
    }

    @Test
    void csvFormatting() {
        assertThat(CsvWriter.escape("plain")).isEqualTo("plain");
        assertThat(CsvWriter.escape("a,b")).isEqualTo("\"a,b\"");
        assertThat(CsvWriter.escape("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"");
        assertThat(CsvWriter.escape("two\nlines")).isEqualTo("\"two\nlines\"");
        assertThat(CsvWriter.escape(null)).isEmpty();
        assertThat(CsvWriter.pct(0.97294)).isEqualTo("97.29");
        assertThat(CsvWriter.pct(1)).isEqualTo("100.00");
        assertThat(CsvWriter.plain(0.1)).isEqualTo("0.1");
        assertThat(CsvWriter.plain(1e-4)).isEqualTo("0.0001");
        assertThat(CsvWriter.plain(1)).isEqualTo("1");
        assertThat(new CsvWriter(ZoneOffset.ofHours(-6)).timestamp(Instant.parse("2026-12-13T15:04:05Z")))
                .isEqualTo("2026-12-13 09:04:05");
        assertThat(ResultsLog.base("MNIST test", "runs")).isEqualTo("mnist-test_runs");
        assertThat(ResultsLog.base("  My Digits (v2)! ", "trials")).isEqualTo("my-digits-v2_trials");
    }

    @Test
    void lockedOutputStreamFailureMidWayIsAlsoQueued() {
        ResultsLog failing = new ResultsLog(workspace, () -> true, CLOCK, file -> new OutputStream() {
            @Override public void write(int b) throws IOException { throw new IOException("locked"); }
        }, ms -> {});
        assertThat(failing.appendTrial("Net", TWO_LAYERS, DATASET, completed("r", 1, 1, 1, 1, 1, 0, 0, 0)).state())
                .isEqualTo(AppendStatus.State.QUEUED);
        assertThat(failing.pendingCount()).isEqualTo(1);
    }
}
