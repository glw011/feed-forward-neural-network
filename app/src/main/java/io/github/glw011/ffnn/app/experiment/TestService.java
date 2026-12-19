package io.github.glw011.ffnn.app.experiment;

import java.time.Clock;
import java.util.Objects;

import io.github.glw011.ffnn.app.data.DatasetInfo;
import io.github.glw011.ffnn.app.data.DatasetLibrary;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.WeightsOrigin;
import io.github.glw011.ffnn.app.task.Task;
import io.github.glw011.ffnn.engine.eval.Evaluator;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.train.Samples;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

/** Tests a trained network on its own, outside an experiment run (FR-54: recorded as trial "-"). */
public final class TestService {

    /** Test progress: images classified so far. */
    public record Progress(int done, int total) {}

    /**
     * What to test. Built on the UI thread with {@link #request}; the network itself isn't copied, so
     * the UI must not change it while the test runs (FR-42).
     */
    public record Request(Network network, WeightsOrigin origin, TrainingSettings settingsUsed, Samples test,
                          String testDatasetName) {
        public Request {
            Objects.requireNonNull(network);
            Objects.requireNonNull(test);
            Objects.requireNonNull(testDatasetName);
        }
    }

    private final Clock clock;

    public TestService() {
        this(Clock.systemUTC());
    }

    TestService(Clock clock) {
        this.clock = clock;
    }

    /**
     * @throws IllegalStateException if the network has no learned weights yet
     */
    public static Request request(NetworkDocument doc, Samples test, String testDatasetName) {
        if (!doc.status().hasLearnedWeights()) {
            throw new IllegalStateException("Train the network before testing it.");
        }
        return new Request(doc.network(), doc.weightsOrigin(), doc.settingsOfCurrentWeights(), test, testDatasetName);
    }

    /**
     * A test of {@code doc} on {@code test}, as a task; the data is loaded from {@code library} when it runs.
     * Call on the UI thread; record the result with {@code doc.recordTest(...)} on the UI thread.
     *
     * @throws IllegalStateException if the network has no learned weights yet
     */
    public Task<Progress, TestRecord> task(NetworkDocument doc, DatasetLibrary library, DatasetInfo test) {
        if (!doc.status().hasLearnedWeights()) throw new IllegalStateException("Train the network before testing it.");
        Network network = doc.network();
        WeightsOrigin origin = doc.weightsOrigin();
        TrainingSettings used = doc.settingsOfCurrentWeights();
        return ctx -> task(new Request(network, origin, used,
                ExperimentService.fitted(library.load(test), network.structure()), test.name())).run(ctx);
    }

    /** The test as a task. Record the result with {@code doc.recordTest(...)} on the UI thread. */
    public Task<Progress, TestRecord> task(Request request) {
        return ctx -> {
            TestResult result = Evaluator.evaluate(request.network(), request.test(),
                    (done, total) -> ctx.progress(new Progress(done, total)), ctx.token());
            return new TestRecord(clock.instant(), request.testDatasetName(), request.origin(), null,
                    request.settingsUsed(), result);
        };
    }
}
