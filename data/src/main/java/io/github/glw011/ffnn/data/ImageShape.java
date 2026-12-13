package io.github.glw011.ffnn.data;

/** Width and height of image samples, in pixels (row-major order). */
public record ImageShape(int width, int height) {
    public ImageShape {
        if (width < 1 || height < 1) throw new IllegalArgumentException("Image size must be positive: " + width + "x" + height);
    }

    public int pixelCount() {
        return width * height;
    }

    @Override
    public String toString() {
        return width + "x" + height;
    }
}
