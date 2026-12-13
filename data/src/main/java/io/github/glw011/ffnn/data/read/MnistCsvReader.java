package io.github.glw011.ffnn.data.read;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import io.github.glw011.ffnn.data.DatasetFormatException;
import io.github.glw011.ffnn.data.RawData;

/**
 * Reads MNIST-style CSV: one sample per line, the label first, then the values (whole numbers 0-255).
 * A header line (first value not a number) is skipped, as are blank lines.
 */
public final class MnistCsvReader implements DatasetReader {
    public static final String ID = "mnist_csv";

    @Override public String id() { return ID; }

    @Override public String description() { return "MNIST-style CSV (label, then pixel values 0-255)"; }

    @Override
    public boolean accepts(List<Path> files) {
        return files.size() == 1 && files.get(0).getFileName().toString().toLowerCase().endsWith(".csv");
    }

    @Override
    public RawData read(List<Path> files) throws IOException {
        if (files.size() != 1) throw new DatasetFormatException("CSV data must be a single file.");
        List<byte[]> pixels = new ArrayList<>();
        List<Integer> labels = new ArrayList<>();
        List<Integer> lines = new ArrayList<>();
        try (BufferedReader in = Files.newBufferedReader(files.get(0), StandardCharsets.UTF_8)) {
            String line;
            int lineNo = 0;
            while ((line = in.readLine()) != null) {
                lineNo++;
                if (lineNo == 1 && !line.isEmpty() && line.charAt(0) == '﻿') line = line.substring(1);
                if (line.isBlank()) continue;
                String[] tokens = line.split(",", -1);
                if (pixels.isEmpty() && labels.isEmpty() && !isInteger(tokens[0].strip())) continue;  // header
                if (tokens.length < 2) {
                    throw new DatasetFormatException("Line " + lineNo + ": expected a label followed by values.");
                }
                int label = parse(tokens[0], lineNo, 1, Integer.MAX_VALUE);
                byte[] values = new byte[tokens.length - 1];
                for (int j = 1; j < tokens.length; j++) values[j - 1] = (byte) parse(tokens[j], lineNo, j + 1, 255);
                labels.add(label);
                pixels.add(values);
                lines.add(lineNo);
            }
        }
        return new RawData(pixels.toArray(new byte[0][]), labels.stream().mapToInt(Integer::intValue).toArray(),
                null, lines.stream().mapToInt(Integer::intValue).toArray());
    }

    private static int parse(String token, int line, int column, int max) throws DatasetFormatException {
        String t = token.strip();
        int value;
        try {
            value = Integer.parseInt(t);
        } catch (NumberFormatException e) {
            // tolerate whole numbers written as decimals, e.g. "12.0"
            try {
                double d = Double.parseDouble(t);
                if (d != Math.rint(d)) throw new NumberFormatException();
                value = (int) d;
            } catch (NumberFormatException e2) {
                throw new DatasetFormatException("Line " + line + ", column " + column + ": '" + t + "' is not a whole number.");
            }
        }
        if (value < 0 || value > max) {
            throw new DatasetFormatException("Line " + line + ", column " + column + ": " + value
                    + " is outside the allowed range 0-" + max + ".");
        }
        return value;
    }

    private static boolean isInteger(String s) {
        if (s.isEmpty()) return false;
        try {
            Double.parseDouble(s);
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }
}
