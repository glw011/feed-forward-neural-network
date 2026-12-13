package io.github.glw011.ffnn.gui.digits;

import java.awt.image.BufferedImage;

import io.github.glw011.ffnn.data.Dataset;
import io.github.glw011.ffnn.data.ImageShape;

/** Draws one sample of a dataset as a picture (FR-73). Other kinds of image data plug in here. */
public interface DigitRenderer {
    /**
     * @param data  the dataset holding the sample
     * @param index the sample's position in it
     * @param shape the image's width and height in pixels, from the dataset's metadata
     * @param scale screen pixels per image pixel
     */
    BufferedImage render(Dataset data, int index, ImageShape shape, int scale);
}
