package io.github.glw011.ffnn.app.persist;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.document.EpochRecord;
import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingRun;
import io.github.glw011.ffnn.app.document.TrainingStatus;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.engine.eval.Misclassification;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.TrainingSettings;

class NetworkRepositoryTest {
    static final NetworkStructure STRUCTURE = NetworkStructure.of(4, List.of(3, 5), 2);

    @TempDir Path dir;
    Workspace workspace;
    NetworkRepository repo;

    @BeforeEach
    void setUp() throws IOException {
        workspace = new Workspace(dir).ensureCreated();
        repo = new NetworkRepository(workspace, Clock.fixed(Instant.parse("2026-12-13T10:00:00Z"), ZoneOffset.UTC));
    }

    static NetworkDocument trainedDoc(String name) {
        NetworkDocument doc = NetworkDocument.createNew(name, STRUCTURE, SettingsLimits.DEFAULT_TRAINING, 1);
        TrainingRun run = new TrainingRun("run-1", 2, 3, 42, new TrainingSettings(5, 32, 0.1),
                Instant.parse("2026-12-13T09:00:00Z"), 12.5,
                List.of(new EpochRecord(1, 0.5, 0.8, 0.82, 2.0), new EpochRecord(2, 0.3, 0.9, null, 2.1)),
                TrainingRun.Outcome.COMPLETED);
        doc.recordTrainingRun(run);
        doc.applyTrainedWeights(Network.create(STRUCTURE, 99), run.origin());
        List<Misclassification> wrong = new ArrayList<>();
        wrong.add(new Misclassification(7, 0, 1, new double[] {0.25, 0.75}));
        TestResult result = new TestResult(10, new int[] {6, 4}, new int[] {5, 4}, new int[][] {{5, 1}, {0, 4}}, wrong);
        doc.recordTest(new TestRecord(Instant.parse("2026-12-13T09:30:00Z"), "MNIST test", run.origin(), 2,
                run.settings(), result));
        doc.recordTest(new TestRecord(Instant.parse("2026-12-13T09:31:00Z"), "custom", null, null,
                run.settings(), new TestResult(1, new int[] {1, 0}, new int[] {1, 0}, new int[][] {{1, 0}, {0, 0}}, List.of())));
        return doc;
    }

    @Test
    void roundTripKeepsEverything() throws IOException {
        NetworkDocument doc = trainedDoc("Two Layers");
        repo.save(doc);
        assertThat(doc.isDirty()).isFalse();

        NetworkDocument back = repo.load("Two Layers");
        assertThat(back.isDirty()).isFalse();
        assertThat(back.name()).isEqualTo("Two Layers");
        assertThat(back.structure()).isEqualTo(doc.structure());
        assertThat(back.settings()).isEqualTo(doc.settings());
        assertThat(back.status()).isEqualTo(TrainingStatus.TRAINED);
        assertThat(back.weightsOrigin()).isEqualTo(doc.weightsOrigin());
        for (int l = 0; l < STRUCTURE.hiddenSizes().size() + 1; l++) {
            assertThat(back.network().layer(l).weights()).isDeepEqualTo(doc.network().layer(l).weights());
            assertThat(back.network().layer(l).biases()).isEqualTo(doc.network().layer(l).biases());
        }
        double[] in = {0.1, 0.2, 0.3, 0.4};
        assertThat(back.network().predict(in).probabilities()).isEqualTo(doc.network().predict(in).probabilities());

        TrainingRun run = back.history().trainingRuns().get(0);
        assertThat(run).usingRecursiveComparison().isEqualTo(doc.history().trainingRuns().get(0));
        assertThat(run.epochs().get(1).testAccuracy()).isNull();
        assertThat(back.history().tests()).hasSize(2);
        TestRecord t = back.history().tests().get(0);
        assertThat(t).usingRecursiveComparison().isEqualTo(doc.history().tests().get(0));
        assertThat(t.result().misclassifications().get(0).probabilities()).containsExactly(0.25, 0.75);
        assertThat(back.history().tests().get(1).trial()).isNull();
        assertThat(back.history().tests().get(1).origin()).isNull();
    }

    @Test
    void untrainedNetworkRoundTrips() throws IOException {
        NetworkDocument doc = NetworkDocument.createNew("Fresh", STRUCTURE, new TrainingSettings(3, 16, 0.05), 5);
        repo.save(doc);
        NetworkDocument back = repo.load("Fresh");
        assertThat(back.status()).isEqualTo(TrainingStatus.UNTRAINED);
        assertThat(back.settings()).isEqualTo(new TrainingSettings(3, 16, 0.05));
        assertThat(back.history().trainingRuns()).isEmpty();
    }

    @Test
    void remembersTheTrainingDatasetAndOlderFilesMeanMnist() throws IOException {
        repo.save(NetworkDocument.createNew("Letters", STRUCTURE, new TrainingSettings(3, 16, 0.05), 5, "my-letters"));
        assertThat(repo.load("Letters").trainingDataset()).isEqualTo("my-letters");

        repo.save(NetworkDocument.createNew("Old", STRUCTURE, new TrainingSettings(3, 16, 0.05), 5));
        Path file = repo.fileFor("Old");
        String json = Files.readString(file);
        assertThat(json).contains(",\"trainingDataset\":\"mnist-training\"");
        Files.writeString(file, json.replace(",\"trainingDataset\":\"mnist-training\"", ""));   // as saved before custom datasets
        assertThat(repo.load("Old").trainingDataset()).isEqualTo("mnist-training");
    }

    @Test
    void fileHasVersionFieldsAndIgnoresUnknownFields() throws IOException {
        repo.save(trainedDoc("Net"));
        Path file = repo.fileFor("Net");
        String json = Files.readString(file);
        assertThat(json).startsWith("{\"formatVersion\":1,\"summary\":").contains("\"appVersion\":");
        Files.writeString(file, json.replaceFirst("\\{", "{\"someFutureField\":{\"x\":[1,2]},"));
        assertThat(repo.load("Net").name()).isEqualTo("Net");
    }

    @Test
    void newerFormatGivesFriendlyError() throws IOException {
        repo.save(trainedDoc("Net"));
        Path file = repo.fileFor("Net");
        Files.writeString(file, Files.readString(file).replace("\"formatVersion\":1", "\"formatVersion\":2"));
        assertThatThrownBy(() -> repo.load("Net")).isInstanceOf(NetworkFileException.class)
                .hasMessageContaining("newer version of the app");
        assertThat(repo.list()).singleElement().satisfies(s -> {
            assertThat(s.readable()).isFalse();
            assertThat(s.problem()).contains("newer version");
        });
    }

    @Test
    void damagedFileGivesFriendlyError() throws IOException {
        Path file = workspace.networks().resolve("Broken" + NetworkRepository.EXTENSION);
        Files.writeString(file, "{\"formatVersion\":1,\"name\":", StandardCharsets.UTF_8);
        assertThatThrownBy(() -> repo.load(file)).isInstanceOf(NetworkFileException.class).hasMessageContaining("damaged");
        assertThat(repo.list()).singleElement().satisfies(s -> {
            assertThat(s.name()).isEqualTo("Broken");
            assertThat(s.readable()).isFalse();
        });
    }

    @Test
    void failedSaveLeavesPreviousFileIntactAndNoTempFile() throws IOException {
        NetworkDocument doc = trainedDoc("Net");
        repo.save(doc);
        byte[] before = Files.readAllBytes(repo.fileFor("Net"));

        doc.updateTrainingSettings(new TrainingSettings(9, 32, 0.1));
        repo.beforeReplace = () -> { throw new UncheckedIOException(new IOException("disk full")); };
        assertThatThrownBy(() -> repo.save(doc)).isInstanceOf(UncheckedIOException.class);

        assertThat(Files.readAllBytes(repo.fileFor("Net"))).isEqualTo(before);
        try (var files = Files.list(workspace.networks())) {
            assertThat(files.map(p -> p.getFileName().toString())).containsExactly("Net" + NetworkRepository.EXTENSION);
        }
        assertThat(doc.isDirty()).isTrue();
    }

    @Test
    void listShowsSummariesSortedByName() throws IOException {
        repo.save(trainedDoc("beta"));
        repo.save(NetworkDocument.createNew("Alpha", NetworkStructure.of(4, List.of(), 2), SettingsLimits.DEFAULT_TRAINING, 1));
        Files.writeString(workspace.networks().resolve("notes.txt"), "ignored");

        List<NetworkSummary> list = repo.list();
        assertThat(list).extracting(NetworkSummary::name).containsExactly("Alpha", "beta");
        NetworkSummary alpha = list.get(0);
        assertThat(alpha.hiddenLayers()).isZero();
        assertThat(alpha.status()).isEqualTo("UNTRAINED");
        assertThat(alpha.bestAccuracy()).isNull();
        NetworkSummary beta = list.get(1);
        assertThat(beta.hiddenLayers()).isEqualTo(2);
        assertThat(beta.hiddenSizes()).containsExactly(3, 5);
        assertThat(beta.structure()).isEqualTo(STRUCTURE.describe());
        assertThat(beta.status()).isEqualTo("TRAINED");
        assertThat(beta.bestAccuracy()).isEqualTo(1.0);
        assertThat(beta.lastModified()).isNotNull();
        assertThat(beta.readable()).isTrue();
    }

    @Test
    void duplicateCheckIgnoresCase() throws IOException {
        repo.save(trainedDoc("My Net"));
        assertThat(repo.findExisting("my net")).contains("My Net");
        assertThat(repo.findExisting("Other")).isEmpty();
    }

    @Test
    void renameMovesFileAndRefusesDuplicates() throws IOException {
        NetworkDocument a = trainedDoc("A");
        repo.save(a);
        repo.save(trainedDoc("B"));

        assertThatThrownBy(() -> repo.rename(a, "b")).isInstanceOf(NetworkFileException.class).hasMessageContaining("\"B\"");
        assertThat(a.name()).isEqualTo("A");

        repo.rename(a, "Renamed");
        assertThat(a.name()).isEqualTo("Renamed");
        assertThat(repo.list()).extracting(NetworkSummary::name).containsExactly("B", "Renamed");
        assertThat(repo.load("Renamed").history().tests()).hasSize(2);

        repo.rename(a, "renamed");
        assertThat(repo.list()).extracting(NetworkSummary::name).containsExactly("B", "renamed");
    }

    @Test
    void invalidNamesAreRejected() {
        assertThatThrownBy(() -> repo.fileFor("../escape")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.fileFor("a/b")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void deleteMovesToTrashWithTimestampOnCollision() throws IOException {
        repo.save(trainedDoc("Gone"));
        Path first = repo.delete("Gone");
        assertThat(first).isEqualTo(workspace.trash().resolve("Gone" + NetworkRepository.EXTENSION));
        assertThat(repo.list()).isEmpty();

        repo.save(trainedDoc("Gone"));
        Path second = repo.delete("Gone");
        assertThat(second.getFileName().toString()).isEqualTo("Gone (20261213-100000)" + NetworkRepository.EXTENSION);
        assertThat(first).exists();
        assertThat(second).exists();

        assertThatThrownBy(() -> repo.delete("Gone")).isInstanceOf(NetworkFileException.class);
    }
}
