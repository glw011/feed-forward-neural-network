package io.github.glw011.ffnn.data;

import java.util.Objects;

/**
 * A validated, immutable set of labelled samples. Pixel values are stored compactly as unsigned
 * bytes (0-255) and normalized to 0-1 as they are read with {@link #copyInput}.
 */
public final class Dataset {
    private final DatasetMeta meta;
    private final byte[][] pixels;
    private final int[] labels;

    private Dataset(DatasetMeta meta, byte[][] pixels, int[] labels) {
        this.meta = meta;
        this.pixels = pixels;
        this.labels = labels;
    }

    /**
     * Validates {@code raw} and builds a dataset.
     *
     * @param classCount number of classes, or null to use (largest label + 1, at least 2)
     * @param imageShape image dimensions, or null to use the shape recorded in the file (if any)
     */
    public static Dataset create(String name, DatasetRole role, String source, RawData raw,
                                 Integer classCount, ImageShape imageShape) throws DatasetFormatException {
        Objects.requireNonNull(raw, "raw");
        int classes = classCount != null ? classCount : inferClassCount(raw.labels());
        DatasetValidator.validate(raw, classes);
        ImageShape shape = imageShape != null ? imageShape : raw.imageShape();
        int inputSize = raw.pixels()[0].length;
        if (shape != null && shape.pixelCount() != inputSize) {
            throw new DatasetFormatException("The image size " + shape + " needs " + shape.pixelCount()
                    + " values per sample, but samples have " + inputSize);
        }
        DatasetMeta meta = new DatasetMeta(name, role, raw.pixels().length, inputSize, classes, shape, source);
        return new Dataset(meta, raw.pixels(), raw.labels());
    }

    private static int inferClassCount(int[] labels) {
        int max = 0;
        for (int l : labels) max = Math.max(max, l);
        return Math.max(2, max + 1);
    }

    public DatasetMeta meta() { return meta; }
    public int size() { return pixels.length; }
    public int inputSize() { return meta.inputSize(); }
    public int classCount() { return meta.classCount(); }
    public int label(int i) { return labels[i]; }

    /** Writes sample {@code i}'s values, normalized to 0-1, into {@code dest}. */
    public void copyInput(int i, double[] dest) {
        byte[] p = pixels[i];
        for (int j = 0; j < p.length; j++) dest[j] = (p[j] & 0xFF) / 255.0;
    }

    /** Raw value (0-255) of value {@code j} of sample {@code i}, e.g. for drawing the image. */
    public int rawValue(int i, int j) {
        return pixels[i][j] & 0xFF;
    }

    /** One-hot target vector for sample {@code i}. */
    public double[] target(int i) {
        double[] t = new double[classCount()];
        t[labels[i]] = 1.0;
        return t;
    }
}
