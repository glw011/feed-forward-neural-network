package io.github.glw011.ffnn.data;

import java.io.IOException;

/** A dataset file is not in the expected format. The message says where and what is wrong. */
public class DatasetFormatException extends IOException {
    public DatasetFormatException(String message) {
        super(message);
    }
}
