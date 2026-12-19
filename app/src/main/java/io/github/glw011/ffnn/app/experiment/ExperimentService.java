package io.github.glw011.ffnn.app.experiment;

import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

import java.util.Set;
import java.util.stream.Collectors;

import io.github.glw011.ffnn.app.data.Compatibility;
import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.app.data.DatasetLibrary;
import io.github.glw011.ffnn.app.data.DatasetSamples;
import io.github.glw011.ffnn.app.document.EpochRecord;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.task.Task;
import io.github.glw011.ffnn.engine.core.CancellationToken;
import io.github.glw011.ffnn.engine.core.CancelledException;
import io.github.glw011.ffnn.engine.eval.Evaluator;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.EpochMetrics;
import io.github.glw011.ffnn.engine.train.Samples;
import io.github.glw011.ffnn.engine.train.Trainer;
import io.github.glw011.ffnn.engine.train.TrainingListener;
import io.github.glw011.ffnn.engine.train.TrainingSettings;
import io.github.glw011.ffnn.engine.train.TrainingUnstableException;

/**
 * Runs an experiment: N trials of training from fresh weights, testing after every epoch, and keeping
 * the best trial (FR-41..FR-47, EN-10). Headless; the GUI only shows the events and the result.
 */
public final class ExperimentService {
    /** Mixed into a trial's seed for the shuffle order, so it isn't the same random stream as initialization. */
    static final long SHUFFLE_SALT = 0x5DEECE66DL;
    private static final long PROGRESS_INTERVAL_NANOS = 100_000_000L;
    private static final DateTimeFormatter RUN_ID = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    /** The training step, replaceable in tests. Same contract as {@link Trainer#train}. */
    @FunctionalInterface
    interface TrainFunction {
        List<EpochMetrics> train(Network network, Samples samples, TrainingSettings settings, long seed,
                                 TrainingListener listener, CancellationToken token);
    }

    private final Clock clock;
    private final LongSupplier randomSeeds;
    private final TrainFunction trainer;

    public ExperimentService() {
        this(Clock.systemDefaultZone(), () -> ThreadLocalRandom.current().nextLong(1, 1_000_000_000L),
                new Trainer()::train);
    }

    ExperimentService(Clock clock, LongSupplier randomSeeds, TrainFunction trainer) {
        this.clock = clock;
        this.randomSeeds = randomSeeds;
        this.trainer = trainer;
    }

    /**
     * An experiment on {@code doc} with its current structure and settings, as a task: it learns from the
     * network's own training dataset and each trial is tested on {@code test}. Reads the document now (call on
     * the UI thread); the data is loaded from {@code library} when the task runs.
     *
     * @throws IllegalArgumentException (when the task runs) if a dataset doesn't fit the network
     */
    public Task<ExperimentEvent, ExperimentResult> task(NetworkDocument doc, int trials, Long seed, DatasetLibrary library,
                                                        DatasetInfo test) {
        NetworkStructure structure = doc.structure();
        TrainingSettings settings = doc.settings();
        String trainingId = doc.trainingDataset();
        Set<String> usedRunIds = doc.history().trainingRuns().stream().map(TrainingRun::runId).collect(Collectors.toSet());
        return ctx -> {
            Samples training = fitted(library.load(trainingId), structure);
            ctx.token().throwIfCancelled();
            Samples testSamples = fitted(library.load(test), structure);
            ExperimentRequest req = new ExperimentRequest(structure, settings, trials, seed, training, testSamples,
                    test.name(), usedRunIds);
            return run(req, e -> deliver(ctx, e), ctx.token());
        };
    }

    /** The dataset as samples for this network, or a clear error if it doesn't fit (FR-94). */
    static Samples fitted(io.github.glw011.ffnn.data.Dataset data, NetworkStructure structure) {
        Compatibility c = Compatibility.check(data.meta(), structure);
        if (!c.ok()) throw new IllegalArgumentException("\"" + data.meta().name() + "\": " + c.explanation());
        return new DatasetSamples(data, structure.outputSize());
    }

    /** Progress updates may be thinned out; "trial finished" events must all arrive. */
    private static void deliver(io.github.glw011.ffnn.app.task.TaskContext<ExperimentEvent> ctx, ExperimentEvent e) {
        if (e instanceof ExperimentEvent.Progress) ctx.progress(e);
        else ctx.event(e);
    }

    /** The experiment as a task for {@link io.github.glw011.ffnn.app.task.TaskRunner}. */
    public Task<ExperimentEvent, ExperimentResult> task(ExperimentRequest request) {
        return ctx -> run(request, e -> deliver(ctx, e), ctx.token());
    }

    /**
     * Runs every trial. Cancelling doesn't throw: the result has {@code cancelled = true} and holds the
     * trials that finished, so they can still be recorded.
     */
    public ExperimentResult run(ExperimentRequest req, Consumer<ExperimentEvent> events, CancellationToken token) {
        Instant runStart = clock.instant();
        String runId = uniqueRunId(RUN_ID.format(runStart.atZone(clock.getZone())), req);
        long baseSeed = req.seed() != null ? req.seed() : randomSeeds.getAsLong();
        long startNanos = System.nanoTime();

        List<TrialResult> finished = new ArrayList<>();
        Network best = null;
        double bestAccuracy = Double.NEGATIVE_INFINITY;
        try {
            for (int k = 1; k <= req.trials(); k++) {
                long seed = baseSeed + (k - 1);
                Network network = Network.create(req.structure(), seed);
                TrialListener listener = new TrialListener(req, k, network, events, token, startNanos);
                Instant trialStart = clock.instant();
                TrainingRun.Outcome outcome;
                try {
                    trainer.train(network, req.training(), req.settings(), seed ^ SHUFFLE_SALT, listener, token);
                    outcome = TrainingRun.Outcome.COMPLETED;
                } catch (TrainingUnstableException e) {
                    outcome = TrainingRun.Outcome.UNSTABLE;
                }
                TrainingRun run = new TrainingRun(runId, k, req.trials(), seed, req.settings(), trialStart,
                        listener.trainSeconds, listener.epochs, outcome);
                TestRecord test = null;
                if (outcome == TrainingRun.Outcome.COMPLETED) {
                    test = new TestRecord(clock.instant(), req.testDatasetName(), run.origin(), k, req.settings(),
                            listener.lastTest);
                    if (test.accuracy() > bestAccuracy) {
                        bestAccuracy = test.accuracy();
                        best = network;
                    }
                }
                TrialResult result = new TrialResult(run, test);
                finished.add(result);
                events.accept(new ExperimentEvent.TrialFinished(result));
            }
        } catch (CancelledException e) {
            return new ExperimentResult(runId, baseSeed, req.trials(), finished, true, best);
        }
        return new ExperimentResult(runId, baseSeed, req.trials(), finished, false, best);
    }

    /** Adds "-2", "-3", ... if two runs start in the same second. */
    private static String uniqueRunId(String base, ExperimentRequest req) {
        String id = base;
        for (int n = 2; req.usedRunIds().contains(id); n++) id = base + "-" + n;
        return id;
    }

    /** Collects one trial's epochs, tests after each epoch, and sends throttled progress events. */
    private static final class TrialListener implements TrainingListener {
        private final ExperimentRequest req;
        private final int trial;
        private final Network network;
        private final Consumer<ExperimentEvent> events;
        private final CancellationToken token;
        private final long runStartNanos;
        final List<EpochRecord> epochs = new ArrayList<>();
        double trainSeconds;
        TestResult lastTest;
        private Double latestAccuracy;
        private long lastProgressNanos;

        TrialListener(ExperimentRequest req, int trial, Network network, Consumer<ExperimentEvent> events,
                      CancellationToken token, long runStartNanos) {
            this.req = req;
            this.trial = trial;
            this.network = network;
            this.events = events;
            this.token = token;
            this.runStartNanos = runStartNanos;
        }

        @Override
        public void onBatch(int epoch, int batch, int batchCount) {
            long now = System.nanoTime();
            if (batch == 1 || now - lastProgressNanos >= PROGRESS_INTERVAL_NANOS) {
                lastProgressNanos = now;
                send(epoch, (double) batch / batchCount, now);
            }
        }

        @Override
        public void onEpochEnd(EpochMetrics m) {
            trainSeconds += m.seconds();
            lastTest = Evaluator.evaluate(network, req.test(), Evaluator.ProgressListener.NONE, token);
            latestAccuracy = lastTest.accuracy();
            epochs.add(new EpochRecord(m.epoch(), m.trainLoss(), m.trainAccuracy(), latestAccuracy, m.seconds()));
            send(m.epoch(), 1.0, System.nanoTime());
        }

        private void send(int epoch, double fraction, long now) {
            double elapsed = (now - runStartNanos) / 1e9;
            int epochCount = req.settings().epochs();
            double done = ((trial - 1) + ((epoch - 1) + fraction) / epochCount) / req.trials();
            Double eta = done >= 0.02 ? elapsed * (1 - done) / done : null;
            events.accept(new ExperimentEvent.Progress(trial, req.trials(), epoch, epochCount, fraction, elapsed,
                    eta, latestAccuracy));
        }
    }
}
