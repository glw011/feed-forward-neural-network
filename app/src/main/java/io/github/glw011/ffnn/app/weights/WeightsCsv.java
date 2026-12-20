package io.github.glw011.ffnn.app.weights;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import io.github.glw011.ffnn.app.document.NetworkDocument;
import io.github.glw011.ffnn.app.document.WeightsImport;
import io.github.glw011.ffnn.app.results.CsvWriter;
import io.github.glw011.ffnn.engine.model.DenseLayer;
import io.github.glw011.ffnn.engine.model.Network;
import io.github.glw011.ffnn.engine.model.NetworkStructure;

/**
 * Reads and writes a network's weights and biases as CSV in the long format of SPEC §6.4 (FR-91, FR-92):
 * <pre>
 * # ffnn-weights v1, structure=784-64-10
 * layer,neuron,input,value
 * 1,0,0,0.0123      ← weight from input 0 to neuron 0 of layer 1
 * 1,0,bias,0.0      ← bias of neuron 0 of layer 1
 * </pre>
 * Layer 1 is the first hidden layer (or the output layer if there are none). Values are written with full
 * precision, so a file read back gives exactly the same network. The format tag doesn't change when the app
 * is renamed, so files keep working across renames.
 */
public final class WeightsCsv {
    public static final String FORMAT = "ffnn-weights";
    public static final int VERSION = 1;
    static final String HEADER = "layer,neuron,input,value";
    /** Any "<name>-weights vN" tag is accepted, e.g. files written under an earlier app name. */
    private static final Pattern FIRST_LINE = Pattern.compile("#\\s*([\\w.-]+)-weights\\s+v(\\d+)\\s*,\\s*structure\\s*=\\s*([0-9-]+)\\s*");
    private static final String BIAS = "bias";

    private WeightsCsv() {}

    /** The CSV text for {@code network}'s weights and biases. */
    public static void write(Network network, Writer out) throws IOException {
        String nl = CsvWriter.NEWLINE;
        out.write("# " + FORMAT + " v" + VERSION + ", structure=" + network.structure().describe() + nl);
        out.write(HEADER + nl);
        StringBuilder row = new StringBuilder(64);
        for (int l = 0; l < network.layerCount(); l++) {
            DenseLayer layer = network.layer(l);
            for (int n = 0; n < layer.size(); n++) {
                double[] w = layer.weights()[n];
                for (int i = 0; i < w.length; i++) {
                    row.setLength(0);
                    row.append(l + 1).append(',').append(n).append(',').append(i).append(',').append(w[i]).append(nl);
                    out.write(row.toString());
                }
                out.write((l + 1) + "," + n + "," + BIAS + "," + layer.biases()[n] + nl);
            }
        }
    }

    /** Writes {@code network} to {@code target}, replacing it; a failure never leaves half a file. */
    public static Path export(Network network, Path target) throws IOException {
        Path dir = target.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path tmp = dir.resolve("." + target.getFileName() + "." + UUID.randomUUID() + ".tmp");
        try {
            try (Writer w = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                write(network, w);
            }
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
        return target;
    }

    /**
     * Reads weights for a network shaped exactly like {@code expected}.
     *
     * @throws WeightsFileException saying what is wrong: a different shape (naming the difference), or the line
     *                              with a bad, duplicate, or missing value
     */
    public static Network read(Reader in, NetworkStructure expected) throws IOException {
        BufferedReader r = in instanceof BufferedReader b ? b : new BufferedReader(in);
        int lineNo = 0;
        String line;
        // First line: the tag and structure.
        do {
            line = r.readLine();
            lineNo++;
            if (line != null && lineNo == 1 && line.startsWith("﻿")) line = line.substring(1);
        } while (line != null && line.isBlank());
        if (line == null) throw new WeightsFileException("The file is empty.");
        Matcher m = FIRST_LINE.matcher(stripCsvPadding(line));
        if (!m.matches()) {
            throw new WeightsFileException("This isn't a weights file. Its first line should look like \"# "
                    + FORMAT + " v1, structure=784-64-10\".");
        }
        int version = Integer.parseInt(m.group(2));
        if (version > VERSION) {
            throw new WeightsFileException("This weights file was made by a newer version of the app (format v" + version + ").");
        }
        String shapeProblem = shapeDifference(m.group(3), expected);
        if (shapeProblem != null) throw new WeightsFileException(shapeProblem);

        // Column names.
        do {
            line = r.readLine();
            lineNo++;
        } while (line != null && line.isBlank());
        if (line == null || !stripCsvPadding(line).replace(" ", "").equalsIgnoreCase(HEADER)) {
            throw new WeightsFileException("Line " + lineNo + ": expected the column names \"" + HEADER + "\".");
        }

        int layers = expected.layerCount();
        double[][][] weights = new double[layers][][];
        double[][] biases = new double[layers][];
        boolean[][][] seenW = new boolean[layers][][];
        boolean[][] seenB = new boolean[layers][];
        for (int l = 0; l < layers; l++) {
            int size = layerSize(expected, l), inputs = layerInputs(expected, l);
            weights[l] = new double[size][inputs];
            biases[l] = new double[size];
            seenW[l] = new boolean[size][inputs];
            seenB[l] = new boolean[size];
        }
        while ((line = r.readLine()) != null) {
            lineNo++;
            if (line.isBlank() || line.startsWith("#")) continue;
            String[] f = line.split(",", -1);
            if (f.length != 4) throw new WeightsFileException("Line " + lineNo + ": expected 4 values (layer, neuron, input, value) but found " + f.length + ".");
            int l = integer(f[0], lineNo, "layer", 1, layers) - 1;
            int n = integer(f[1], lineNo, "neuron", 0, layerSize(expected, l) - 1);
            String input = f[2].strip();
            double value;
            try {
                value = Double.parseDouble(f[3].strip());
            } catch (NumberFormatException e) {
                throw new WeightsFileException("Line " + lineNo + ": '" + f[3].strip() + "' is not a number.");
            }
            if (!Double.isFinite(value)) throw new WeightsFileException("Line " + lineNo + ": the value must be a finite number.");
            if (input.equalsIgnoreCase(BIAS)) {
                if (seenB[l][n]) throw new WeightsFileException("Line " + lineNo + ": the bias of layer " + (l + 1) + ", neuron " + n + " appears twice.");
                seenB[l][n] = true;
                biases[l][n] = value;
            } else {
                int i = integer(input, lineNo, "input", 0, layerInputs(expected, l) - 1);
                if (seenW[l][n][i]) {
                    throw new WeightsFileException("Line " + lineNo + ": the weight of layer " + (l + 1) + ", neuron " + n
                            + ", input " + i + " appears twice.");
                }
                seenW[l][n][i] = true;
                weights[l][n][i] = value;
            }
        }
        long missing = 0;
        String first = null;
        for (int l = 0; l < layers; l++) {
            for (int n = 0; n < seenB[l].length; n++) {
                for (int i = 0; i < seenW[l][n].length; i++) {
                    if (!seenW[l][n][i]) {
                        missing++;
                        if (first == null) first = "layer " + (l + 1) + ", neuron " + n + ", input " + i;
                    }
                }
                if (!seenB[l][n]) {
                    missing++;
                    if (first == null) first = "the bias of layer " + (l + 1) + ", neuron " + n;
                }
            }
        }
        if (missing > 0) {
            throw new WeightsFileException("The file is missing " + missing + (missing == 1 ? " value" : " values")
                    + ", starting with " + first + ". It may be incomplete.");
        }
        return Network.fromParameters(expected, weights, biases);
    }

    public static Network read(Path file, NetworkStructure expected) throws IOException {
        try (Reader r = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return read(r, expected);
        }
    }

    /**
     * Reads {@code file} and, only if it is complete and fits, puts its weights into {@code doc} and records the
     * import (status TRAINED_IMPORTED, FR-92). If anything is wrong, {@code doc} is left exactly as it was.
     */
    public static void importInto(NetworkDocument doc, Path file, Clock clock) throws IOException {
        Network weights = read(file, doc.structure());
        doc.applyImportedWeights(weights, new WeightsImport(clock.instant(), file.getFileName().toString()));
    }

    /**
     * How the file's structure differs from the network's, in plain words, or null if they match.
     * Structures are written like "784-64-10": inputs, each hidden layer, outputs.
     */
    static String shapeDifference(String fileStructure, NetworkStructure expected) {
        String here = expected.describe();
        if (fileStructure.equals(here)) return null;
        List<Integer> file = new ArrayList<>();
        for (String part : fileStructure.split("-")) {
            if (part.isEmpty()) return "The file's structure \"" + fileStructure + "\" can't be read.";
            file.add(Integer.parseInt(part));
        }
        String lead = "These weights are for a " + fileStructure + " network, but this network is " + here + ". ";
        if (file.size() < 2) return lead;
        int fileHidden = file.size() - 2, hidden = expected.hiddenSizes().size();
        if (file.get(0) != expected.inputSize()) {
            return lead + "The file has " + file.get(0) + " inputs; this network has " + expected.inputSize() + ".";
        }
        if (fileHidden != hidden) {
            return lead + "The file has " + fileHidden + " hidden " + (fileHidden == 1 ? "layer" : "layers") + "; this network has " + hidden + ".";
        }
        for (int i = 0; i < hidden; i++) {
            if (file.get(i + 1).intValue() != expected.hiddenSizes().get(i)) {
                return lead + "Hidden layer " + (i + 1) + " has " + file.get(i + 1) + " neurons in the file; this network has "
                        + expected.hiddenSizes().get(i) + ".";
            }
        }
        return lead + "The file has " + file.get(file.size() - 1) + " outputs; this network has " + expected.outputSize() + ".";
    }

    /** Excel may save the comment line as "# ffnn-weights v1, structure=…" padded with commas. */
    private static String stripCsvPadding(String line) {
        String s = line.strip();
        while (s.endsWith(",")) s = s.substring(0, s.length() - 1).strip();
        if (s.length() >= 2 && s.startsWith("\"") && s.endsWith("\"")) s = s.substring(1, s.length() - 1).replace("\"\"", "\"");
        return s;
    }

    private static int integer(String token, int line, String what, int min, int max) throws WeightsFileException {
        String t = token.strip();
        int v;
        try {
            v = Integer.parseInt(t);
        } catch (NumberFormatException e) {
            throw new WeightsFileException("Line " + line + ": the " + what + " '" + t + "' is not a whole number.");
        }
        if (v < min || v > max) {
            throw new WeightsFileException("Line " + line + ": " + what + " " + v + " doesn't exist (it should be " + min + "-" + max + ").");
        }
        return v;
    }

    private static int layerSize(NetworkStructure s, int l) {
        return l < s.hiddenSizes().size() ? s.hiddenSizes().get(l) : s.outputSize();
    }

    private static int layerInputs(NetworkStructure s, int l) {
        return l == 0 ? s.inputSize() : s.hiddenSizes().get(l - 1);
    }
}
