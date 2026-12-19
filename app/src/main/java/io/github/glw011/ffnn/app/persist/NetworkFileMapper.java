package io.github.glw011.ffnn.app.persist;

import java.time.Instant;
import java.util.List;

import io.github.glw011.ffnn.app.AppConfig;
import io.github.glw011.ffnn.app.document.EpochRecord;
import io.github.glw011.ffnn.app.document.History;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.document.TrainingStatus;
import io.github.glw011.ffnn.app.document.WeightsOrigin;
import io.github.glw011.ffnn.app.persist.NetworkFile.*;
import io.github.glw011.ffnn.engine.eval.Misclassification;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.DenseLayer;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

/** Converts between {@link NetworkDocument} and the {@link NetworkFile} records. */
final class NetworkFileMapper {
    private NetworkFileMapper() {}

    static Root toFile(NetworkDocument doc, Instant savedAt) {
        Network n = doc.network();
        double[][][] weights = new double[n.layerCount()][][];
        double[][] biases = new double[n.layerCount()][];
        for (int l = 0; l < n.layerCount(); l++) {
            DenseLayer layer = n.layer(l);
            weights[l] = layer.weights();
            biases[l] = layer.biases();
        }
        NetworkStructure s = doc.structure();
        Double best = doc.history().bestTest().map(TestRecord::accuracy).orElse(null);
        Summary summary = new Summary(doc.name(), s.hiddenLayerCount(), s.hiddenSizes(), s.describe(),
                doc.status().name(), best, doc.history().tests().size());
        return new Root(NetworkFile.FORMAT_VERSION, summary, AppConfig.get().version(), doc.name(), savedAt.toString(),
                toFile(s), toFile(doc.settings()), doc.status().name(), toFile(doc.weightsOrigin()), weights, biases,
                new HistoryDto(doc.history().trainingRuns().stream().map(NetworkFileMapper::toFile).toList(),
                        doc.history().tests().stream().map(NetworkFileMapper::toFile).toList(),
                        doc.history().imports().stream().map(i -> new NetworkFile.Import(i.importedAt().toString(), i.fileName())).toList()),
                doc.trainingDataset());
    }

    static NetworkDocument fromFile(Root f) {
        NetworkStructure structure = new NetworkStructure(f.structure().inputSize(), f.structure().hiddenSizes(),
                f.structure().outputSize(), f.structure().hiddenActivation(), f.structure().outputActivation(),
                f.structure().loss(), f.structure().hiddenInitializer(), f.structure().outputInitializer());
        Network network = Network.fromParameters(structure, f.weights(), f.biases());
        List<TrainingRun> runs = f.history() == null || f.history().trainingRuns() == null ? List.of()
                : f.history().trainingRuns().stream().map(NetworkFileMapper::fromFile).toList();
        List<TestRecord> tests = f.history() == null || f.history().tests() == null ? List.of()
                : f.history().tests().stream().map(NetworkFileMapper::fromFile).toList();
        List<io.github.glw011.ffnn.app.document.WeightsImport> imports = f.history() == null || f.history().imports() == null
                ? List.of()
                : f.history().imports().stream()
                        .map(i -> new io.github.glw011.ffnn.app.document.WeightsImport(Instant.parse(i.importedAt()), i.fileName()))
                        .toList();
        return new NetworkDocument(f.name(), network, fromFile(f.trainingSettings()), TrainingStatus.valueOf(f.status()),
                fromFile(f.weightsOrigin()), new History(runs, tests, imports), f.trainingDataset());
    }

    private static Structure toFile(NetworkStructure s) {
        return new Structure(s.inputSize(), s.hiddenSizes(), s.outputSize(), s.hiddenActivation(), s.outputActivation(),
                s.loss(), s.hiddenInitializer(), s.outputInitializer());
    }

    private static Settings toFile(TrainingSettings s) {
        return s == null ? null : new Settings(s.epochs(), s.batchSize(), s.learningRate());
    }

    private static TrainingSettings fromFile(Settings s) {
        return s == null ? null : new TrainingSettings(s.epochs(), s.batchSize(), s.learningRate());
    }

    private static Origin toFile(WeightsOrigin o) {
        return o == null ? null : new Origin(o.runId(), o.trial());
    }

    private static WeightsOrigin fromFile(Origin o) {
        return o == null ? null : new WeightsOrigin(o.runId(), o.trial());
    }

    private static Run toFile(TrainingRun r) {
        return new Run(r.runId(), r.trial(), r.trialsInRun(), r.seed(), toFile(r.settings()), r.startedAt().toString(),
                r.trainSeconds(), r.epochs().stream().map(e -> new Epoch(e.epoch(), e.trainLoss(), e.trainAccuracy(),
                        e.testAccuracy(), e.seconds())).toList(), r.outcome().name());
    }

    private static TrainingRun fromFile(Run r) {
        return new TrainingRun(r.runId(), r.trial(), r.trialsInRun(), r.seed(), fromFile(r.settings()),
                Instant.parse(r.startedAt()), r.trainSeconds(),
                r.epochs() == null ? List.of() : r.epochs().stream().map(e -> new EpochRecord(e.epoch(), e.trainLoss(),
                        e.trainAccuracy(), e.testAccuracy(), e.seconds())).toList(),
                TrainingRun.Outcome.valueOf(r.outcome()));
    }

    private static Test toFile(TestRecord t) {
        TestResult r = t.result();
        return new Test(t.timestamp().toString(), t.datasetName(), toFile(t.origin()), t.trial(), toFile(t.settingsUsed()),
                new Result(r.total(), r.perClassTotal(), r.perClassCorrect(), r.confusion(),
                        r.misclassifications().stream().map(m -> new Miss(m.index(), m.trueLabel(), m.predictedLabel(),
                                m.probabilities())).toList()));
    }

    private static TestRecord fromFile(Test t) {
        Result r = t.result();
        TestResult result = new TestResult(r.total(), r.perClassTotal(), r.perClassCorrect(), r.confusion(),
                r.misclassifications() == null ? List.of() : r.misclassifications().stream()
                        .map(m -> new Misclassification(m.index(), m.trueLabel(), m.predictedLabel(), m.probabilities())).toList());
        return new TestRecord(Instant.parse(t.timestamp()), t.datasetName(), fromFile(t.origin()), t.trial(),
                fromFile(t.settingsUsed()), result);
    }
}
