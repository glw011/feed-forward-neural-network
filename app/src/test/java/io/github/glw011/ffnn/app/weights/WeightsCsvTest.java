package io.github.glw011.ffnn.app.weights;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.SettingsLimits;
import io.github.glw011.ffnn.app.document.TestRecord;
import io.github.glw011.ffnn.app.document.TrainingStatus;
import io.github.glw011.ffnn.app.document.WeightsImport;
import io.github.glw011.ffnn.app.persist.NetworkRepository;
import io.github.glw011.ffnn.app.workspace.Workspace;
import io.github.glw011.ffnn.engine.eval.Evaluator;
import io.github.glw011.ffnn.engine.eval.TestResult;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;
import io.github.glw011.ffnn.engine.train.Samples;

class WeightsCsvTest {
    private static final NetworkStructure SHAPE = NetworkStructure.of(4, List.of(3), 2);
    private static final Instant NOW = Instant.parse("2026-12-19T12:00:00Z");

    @TempDir Path dir;

    private static String csv(Network n) throws IOException {
        StringWriter w = new StringWriter();
        WeightsCsv.write(n, w);
        return w.toString();
    }

    private static Network read(String text, NetworkStructure expected) throws IOException {
        return WeightsCsv.read(new StringReader(text), expected);
    }

    @Test
    void writesTheLongFormat() throws IOException {
        String text = csv(Network.create(SHAPE, 1));
        List<String> lines = text.lines().toList();
        assertThat(lines.get(0)).isEqualTo("# ffnn-weights v1, structure=4-3-2");
        assertThat(lines.get(1)).isEqualTo("layer,neuron,input,value");
        assertThat(lines.get(2)).startsWith("1,0,0,");
        assertThat(lines.get(6)).startsWith("1,0,bias,");
        assertThat(lines.get(7)).startsWith("1,1,0,");
        assertThat(lines.get(lines.size() - 1)).startsWith("2,1,bias,");
        // 3 neurons × (4 weights + bias) + 2 neurons × (3 weights + bias), plus the two header lines
        assertThat(lines).hasSize(3 * 5 + 2 * 4 + 2);
        assertThat(text).contains("\r\n");
    }

    @Test
    void roundTripGivesTheSameNetworkAndTheSameScore() throws IOException {
        NetworkStructure mnistLike = NetworkStructure.of(784, List.of(16, 8), 10);
        Network original = Network.create(mnistLike, 42);
        Path file = WeightsCsv.export(original, dir.resolve("w.csv"));

        NetworkDocument fresh = NetworkDocument.createNew("Fresh", mnistLike, SettingsLimits.DEFAULT_TRAINING, 7);
        WeightsCsv.importInto(fresh, file, Clock.fixed(NOW, ZoneOffset.UTC));

        for (int l = 0; l < original.layerCount(); l++) {
            assertThat(fresh.network().layer(l).weights()).isDeepEqualTo(original.layer(l).weights());
            assertThat(fresh.network().layer(l).biases()).isEqualTo(original.layer(l).biases());
        }
        Samples samples = randomSamples(784, 10, 200);
        TestResult before = Evaluator.evaluate(original, samples);
        TestResult after = Evaluator.evaluate(fresh.network(), samples);
        assertThat(after.accuracy()).isEqualTo(before.accuracy());
        assertThat(after.confusion()).isDeepEqualTo(before.confusion());
    }

    @Test
    void importMarksTheNetworkAndRecordsItInTheHistory() throws IOException {
        Path file = WeightsCsv.export(Network.create(SHAPE, 1), dir.resolve("from-friend.csv"));
        NetworkDocument doc = NetworkDocument.createNew("N", SHAPE, SettingsLimits.DEFAULT_TRAINING, 7);
        WeightsCsv.importInto(doc, file, Clock.fixed(NOW, ZoneOffset.UTC));

        assertThat(doc.status()).isEqualTo(TrainingStatus.TRAINED_IMPORTED);
        assertThat(doc.weightsOrigin()).isNull();
        assertThat(doc.isDirty()).isTrue();
        assertThat(doc.history().imports()).containsExactly(new WeightsImport(NOW, "from-friend.csv"));
    }

    @Test
    void theScoreOfEarlierImportedWeightsIsNotCarriedOver() throws IOException {
        NetworkDocument doc = NetworkDocument.createNew("N", SHAPE, SettingsLimits.DEFAULT_TRAINING, 7);
        Path file = WeightsCsv.export(Network.create(SHAPE, 1), dir.resolve("a.csv"));
        WeightsCsv.importInto(doc, file, Clock.fixed(NOW, ZoneOffset.UTC));
        TestResult r = Evaluator.evaluate(doc.network(), randomSamples(4, 2, 10));
        doc.recordTest(new TestRecord(NOW.plusSeconds(5), "T", null, null, null, r));
        assertThat(doc.currentScore()).isPresent();

        WeightsCsv.importInto(doc, file, Clock.fixed(NOW.plusSeconds(60), ZoneOffset.UTC));
        assertThat(doc.currentScore()).isEmpty();   // these weights haven't been tested yet
        assertThat(doc.history().tests()).hasSize(1);
        assertThat(doc.history().imports()).hasSize(2);
    }

    @Test
    void importsAreSavedWithTheNetwork() throws IOException {
        Workspace ws = new Workspace(dir.resolve("ws")).ensureCreated();
        NetworkRepository repo = new NetworkRepository(ws);
        NetworkDocument doc = NetworkDocument.createNew("Saved", SHAPE, SettingsLimits.DEFAULT_TRAINING, 7);
        WeightsCsv.importInto(doc, WeightsCsv.export(Network.create(SHAPE, 1), dir.resolve("w.csv")), Clock.fixed(NOW, ZoneOffset.UTC));
        repo.save(doc);
        NetworkDocument back = repo.load("Saved");
        assertThat(back.status()).isEqualTo(TrainingStatus.TRAINED_IMPORTED);
        assertThat(back.history().imports()).containsExactly(new WeightsImport(NOW, "w.csv"));
    }

    @Test
    void aDifferentShapeChangesNothingAndNamesTheDifference() throws IOException {
        String text = csv(Network.create(NetworkStructure.of(4, List.of(5), 2), 1));
        NetworkDocument doc = NetworkDocument.createNew("N", SHAPE, SettingsLimits.DEFAULT_TRAINING, 7);
        double[][] before = doc.network().layer(0).weights().clone();
        Path file = Files.writeString(dir.resolve("other.csv"), text);

        assertThatThrownBy(() -> WeightsCsv.importInto(doc, file, Clock.systemUTC()))
                .isInstanceOf(WeightsFileException.class)
                .hasMessageContaining("4-5-2 network, but this network is 4-3-2")
                .hasMessageContaining("Hidden layer 1 has 5 neurons in the file; this network has 3");
        assertThat(doc.status()).isEqualTo(TrainingStatus.UNTRAINED);
        assertThat(doc.network().layer(0).weights()).isDeepEqualTo(before);
        assertThat(doc.history().imports()).isEmpty();
    }

    @Test
    void shapeDifferencesAreNamed() {
        assertThat(WeightsCsv.shapeDifference("4-3-2", SHAPE)).isNull();
        assertThat(WeightsCsv.shapeDifference("784-3-2", SHAPE)).contains("The file has 784 inputs; this network has 4.");
        assertThat(WeightsCsv.shapeDifference("4-3-3-2", SHAPE)).contains("The file has 2 hidden layers; this network has 1.");
        assertThat(WeightsCsv.shapeDifference("4-2", SHAPE)).contains("0 hidden layers");
        assertThat(WeightsCsv.shapeDifference("4-3-10", SHAPE)).contains("The file has 10 outputs; this network has 2.");
    }

    @Test
    void badFilesSayWhatAndWhere() throws IOException {
        String good = csv(Network.create(SHAPE, 1));
        List<String> lines = new java.util.ArrayList<>(good.lines().toList());

        assertThatThrownBy(() -> read("", SHAPE)).hasMessageContaining("empty");
        assertThatThrownBy(() -> read("label,p1\n0,1\n", SHAPE)).hasMessageContaining("isn't a weights file");
        assertThatThrownBy(() -> read("# ffnn-weights v2, structure=4-3-2\n", SHAPE)).hasMessageContaining("newer version");
        assertThatThrownBy(() -> read("# ffnn-weights v1, structure=4-3-2\nfoo,bar\n", SHAPE)).hasMessageContaining("Line 2").hasMessageContaining("column names");

        List<String> badValue = new java.util.ArrayList<>(lines);
        badValue.set(4, "1,0,2,abc");
        assertThatThrownBy(() -> read(String.join("\n", badValue), SHAPE)).hasMessageContaining("Line 5: 'abc' is not a number");

        List<String> badNeuron = new java.util.ArrayList<>(lines);
        badNeuron.set(4, "1,9,2,0.5");
        assertThatThrownBy(() -> read(String.join("\n", badNeuron), SHAPE)).hasMessageContaining("Line 5: neuron 9 doesn't exist (it should be 0-2)");

        List<String> duplicate = new java.util.ArrayList<>(lines);
        duplicate.set(4, duplicate.get(3));
        assertThatThrownBy(() -> read(String.join("\n", duplicate), SHAPE)).hasMessageContaining("Line 5").hasMessageContaining("appears twice");

        List<String> missing = new java.util.ArrayList<>(lines.subList(0, lines.size() - 3));
        assertThatThrownBy(() -> read(String.join("\n", missing), SHAPE)).hasMessageContaining("missing 3 values").hasMessageContaining("layer 2, neuron 1, input 1");

        List<String> nan = new java.util.ArrayList<>(lines);
        nan.set(4, "1,0,2,NaN");
        assertThatThrownBy(() -> read(String.join("\n", nan), SHAPE)).hasMessageContaining("finite");
    }

    @Test
    void toleratesWhatSpreadsheetsDoToTheFile() throws IOException {
        Network original = Network.create(SHAPE, 3);
        // A BOM, a quoted and comma-padded first line, spaces after commas, an older name in the tag.
        String text = "﻿\"# digit-lab-weights v1, structure=4-3-2\",,,\r\n" + csv(original).lines().skip(1)
                .map(l -> l.replace(",", ", ")).reduce("", (a, b) -> a + b + "\r\n");
        Network back = read(text, SHAPE);
        assertThat(back.layer(1).biases()).isEqualTo(original.layer(1).biases());
    }

    private static Samples randomSamples(int inputs, int classes, int n) {
        Random rng = new Random(5);
        double[][] x = new double[n][inputs];
        int[] y = new int[n];
        for (int i = 0; i < n; i++) {
            for (int j = 0; j < inputs; j++) x[i][j] = rng.nextDouble();
            y[i] = rng.nextInt(classes);
        }
        return new Samples() {
            @Override public int size() { return n; }
            @Override public int inputSize() { return inputs; }
            @Override public int classCount() { return classes; }
            @Override public void copyInput(int i, double[] dest) { System.arraycopy(x[i], 0, dest, 0, inputs); }
            @Override public int label(int i) { return y[i]; }
        };
    }
}
