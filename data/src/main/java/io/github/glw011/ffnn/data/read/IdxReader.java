package io.github.glw011.ffnn.data.read;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.GZIPInputStream;

import io.github.glw011.ffnn.data.DatasetFormatException;
import io.github.glw011.ffnn.data.ImageShape;
import io.github.glw011.ffnn.data.RawData;

/**
 * Reads the IDX format used by the original MNIST files: an image file (magic {@code 0x00000803})
 * and a label file (magic {@code 0x00000801}), each optionally gzip-compressed.
 */
public final class IdxReader implements DatasetReader {
    public static final String ID = "idx";
    public static final int IMAGES_MAGIC = 0x00000803;
    public static final int LABELS_MAGIC = 0x00000801;

    @Override public String id() { return ID; }

    @Override public String description() { return "IDX image + label files (as in the original MNIST, .gz or raw)"; }

    @Override
    public boolean accepts(List<Path> files) throws IOException {
        if (files.size() != 2) return false;
        int a = magicOf(files.get(0)), b = magicOf(files.get(1));
        return (a == IMAGES_MAGIC && b == LABELS_MAGIC) || (a == LABELS_MAGIC && b == IMAGES_MAGIC);
    }

    @Override
    public RawData read(List<Path> files) throws IOException {
        if (files.size() != 2) throw new DatasetFormatException("IDX data needs exactly 2 files (images and labels).");
        Path images = magicOf(files.get(0)) == IMAGES_MAGIC ? files.get(0) : files.get(1);
        Path labels = images == files.get(0) ? files.get(1) : files.get(0);
        try (InputStream img = Files.newInputStream(images); InputStream lbl = Files.newInputStream(labels)) {
            return read(img, lbl);
        }
    }

    /** Reads from streams (e.g. bundled classpath resources). Detects gzip automatically. */
    public static RawData read(InputStream imageStream, InputStream labelStream) throws IOException {
        DataInputStream img = new DataInputStream(maybeGunzip(imageStream));
        DataInputStream lbl = new DataInputStream(maybeGunzip(labelStream));
        try {
            int magic = img.readInt();
            if (magic != IMAGES_MAGIC) {
                throw new DatasetFormatException("The image file is not an IDX image file (magic number "
                        + Integer.toHexString(magic) + ").");
            }
            int count = img.readInt(), rows = img.readInt(), cols = img.readInt();
            magic = lbl.readInt();
            if (magic != LABELS_MAGIC) {
                throw new DatasetFormatException("The label file is not an IDX label file (magic number "
                        + Integer.toHexString(magic) + ").");
            }
            int labelCount = lbl.readInt();
            if (count != labelCount) {
                throw new DatasetFormatException("The image file has " + count + " images but the label file has "
                        + labelCount + " labels.");
            }
            if (count < 0 || rows < 1 || cols < 1) {
                throw new DatasetFormatException("The image file header is invalid: " + count + " images of " + rows + "x" + cols);
            }
            byte[][] pixels = new byte[count][rows * cols];
            for (int i = 0; i < count; i++) img.readFully(pixels[i]);
            byte[] rawLabels = new byte[count];
            lbl.readFully(rawLabels);
            int[] labels = new int[count];
            for (int i = 0; i < count; i++) labels[i] = rawLabels[i] & 0xFF;
            return new RawData(pixels, labels, new ImageShape(cols, rows), null);
        } catch (EOFException e) {
            throw new DatasetFormatException("The IDX file ended early; it may be incomplete or damaged.");
        }
    }

    private static InputStream maybeGunzip(InputStream in) throws IOException {
        BufferedInputStream buffered = new BufferedInputStream(in, 1 << 16);
        buffered.mark(2);
        int b1 = buffered.read(), b2 = buffered.read();
        buffered.reset();
        return (b1 == 0x1f && b2 == 0x8b) ? new BufferedInputStream(new GZIPInputStream(buffered, 1 << 16)) : buffered;
    }

    private static int magicOf(Path file) throws IOException {
        try (DataInputStream in = new DataInputStream(maybeGunzip(Files.newInputStream(file)))) {
            return in.readInt();
        } catch (EOFException | java.util.zip.ZipException e) {
            return -1;
        }
    }
}
