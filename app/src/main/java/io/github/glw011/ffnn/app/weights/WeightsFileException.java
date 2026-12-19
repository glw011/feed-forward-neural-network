package io.github.glw011.ffnn.app.weights;

import java.io.IOException;

/** A weights CSV can't be used. The message says what is wrong, in plain words. */
public class WeightsFileException extends IOException {
    public WeightsFileException(String message) {
        super(message);
    }
}
