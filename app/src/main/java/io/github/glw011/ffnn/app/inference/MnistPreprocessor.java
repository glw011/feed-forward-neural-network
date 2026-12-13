package io.github.glw011.ffnn.app.inference;

/**
 * Turns a drawing into the kind of picture MNIST is made of (FR-81): crop to the ink, scale it to fit a
 * 20×20 box keeping its shape, average the pixels it covers (anti-aliased grayscale), then place it in a
 * 28×28 frame so its centre of mass is in the middle. Values are 0 (paper) to 1 (ink).
 */
public final class MnistPreprocessor {
    public static final int SIZE = 28;
    public static final int BOX = 20;
    /** Values at or below this count as empty paper when finding the ink. */
    private static final double EMPTY = 0.01;

    private MnistPreprocessor() {}

    /**
     * @param ink    the drawing, row by row, 0 (paper) to 1 (ink)
     * @param width  drawing width in pixels
     * @param height drawing height in pixels
     * @return 28 × 28 = 784 values, row by row; all zeros if nothing is drawn
     */
    public static double[] process(double[] ink, int width, int height) {
        if (ink.length != width * height) throw new IllegalArgumentException("Expected " + width * height + " values");
        double[] out = new double[SIZE * SIZE];
        int minX = width, minY = height, maxX = -1, maxY = -1;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (ink[y * width + x] > EMPTY) {
                    minX = Math.min(minX, x);
                    maxX = Math.max(maxX, x);
                    minY = Math.min(minY, y);
                    maxY = Math.max(maxY, y);
                }
            }
        }
        if (maxX < 0) return out;

        int bw = maxX - minX + 1, bh = maxY - minY + 1;
        double scale = (double) BOX / Math.max(bw, bh);
        int tw = Math.max(1, (int) Math.round(bw * scale));
        int th = Math.max(1, (int) Math.round(bh * scale));
        double[] small = resample(ink, width, minX, minY, bw, bh, tw, th);

        // Centre of mass of the scaled digit, then the whole-pixel shift that moves it to the frame's centre,
        // kept small enough that no ink falls off the frame.
        double mass = 0, cx = 0, cy = 0;
        for (int y = 0; y < th; y++) {
            for (int x = 0; x < tw; x++) {
                double v = small[y * tw + x];
                mass += v;
                cx += v * (x + 0.5);
                cy += v * (y + 0.5);
            }
        }
        int left = (int) Math.round(SIZE / 2.0 - cx / mass);
        int top = (int) Math.round(SIZE / 2.0 - cy / mass);
        left = Math.max(0, Math.min(SIZE - tw, left));
        top = Math.max(0, Math.min(SIZE - th, top));
        for (int y = 0; y < th; y++) {
            for (int x = 0; x < tw; x++) out[(top + y) * SIZE + left + x] = Math.min(1, Math.max(0, small[y * tw + x]));
        }
        return out;
    }

    /** Box-filter (area-average) resample of a source rectangle to tw × th. */
    private static double[] resample(double[] src, int srcWidth, int x0, int y0, int bw, int bh, int tw, int th) {
        double[] out = new double[tw * th];
        double sx = (double) bw / tw, sy = (double) bh / th;
        for (int ty = 0; ty < th; ty++) {
            double fy0 = ty * sy, fy1 = fy0 + sy;
            for (int tx = 0; tx < tw; tx++) {
                double fx0 = tx * sx, fx1 = fx0 + sx;
                double sum = 0, area = 0;
                for (int y = (int) fy0; y < Math.min(bh, Math.ceil(fy1)); y++) {
                    double wy = Math.min(fy1, y + 1) - Math.max(fy0, y);
                    if (wy <= 0) continue;
                    for (int x = (int) fx0; x < Math.min(bw, Math.ceil(fx1)); x++) {
                        double wx = Math.min(fx1, x + 1) - Math.max(fx0, x);
                        if (wx <= 0) continue;
                        sum += src[(y0 + y) * srcWidth + x0 + x] * wx * wy;
                        area += wx * wy;
                    }
                }
                out[ty * tw + tx] = area == 0 ? 0 : sum / area;
            }
        }
        return out;
    }
}
