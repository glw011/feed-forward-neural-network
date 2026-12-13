package io.github.glw011.ffnn.data;

import java.util.Objects;
import java.util.Optional;

/**
 * Facts about a dataset.
 *
 * @param name       display name, e.g. "MNIST test"
 * @param role       training or test
 * @param size       number of samples
 * @param inputSize  values per sample (e.g. 784 pixels)
 * @param classCount number of classes (e.g. 10 digits)
 * @param imageShape image dimensions, or null if the samples aren't images
 * @param source     where the data came from (for display and attribution)
 */
public record DatasetMeta(String name, DatasetRole role, int size, int inputSize, int classCount,
                          ImageShape imageShape, String source) {

    public DatasetMeta {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(role, "role");
        Objects.requireNonNull(source, "source");
        if (imageShape != null && imageShape.pixelCount() != inputSize) {
            throw new IllegalArgumentException("Image size " + imageShape + " has " + imageShape.pixelCount()
                    + " pixels but samples have " + inputSize + " values");
        }
    }

    public Optional<ImageShape> image() {
        return Optional.ofNullable(imageShape);
    }
}
