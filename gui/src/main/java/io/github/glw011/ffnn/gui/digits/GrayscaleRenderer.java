package io.github.glw011.ffnn.gui.digits;

import java.awt.image.BufferedImage;

import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.data.ImageShape;

/**
 * Draws each value (0-255) as a gray square. MNIST stores ink as high values on a 0 background, so the
 * picture is inverted to look like pencil on paper.
 */
public final class GrayscaleRenderer implements DigitRenderer {
    private final boolean inkOnPaper;

    public GrayscaleRenderer() {
        this(true);
    }

    public GrayscaleRenderer(boolean inkOnPaper) {
        this.inkOnPaper = inkOnPaper;
    }

    @Override public BufferedImage render(Dataset data, int index, ImageShape shape, int scale) {
        if (scale < 1) throw new IllegalArgumentException("scale must be at least 1");
        int w = shape.width(), h = shape.height();
        BufferedImage img = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int v = data.rawValue(index, y * w + x);
                int g = inkOnPaper ? 255 - v : v;
                int rgb = (g << 16) | (g << 8) | g;
                for (int dy = 0; dy < scale; dy++) {
                    for (int dx = 0; dx < scale; dx++) img.setRGB(x * scale + dx, y * scale + dy, rgb);
                }
            }
        }
        return img;
    }
}
