package io.github.glw011.ffnn.app.persist;

import java.io.IOException;

/** A network file couldn't be read or written. The message is suitable to show the user. */
public class NetworkFileException extends IOException {
    public NetworkFileException(String message) {
        super(message);
    }

    public NetworkFileException(String message, Throwable cause) {
        super(message, cause);
    }
}
