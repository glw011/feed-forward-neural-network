package io.github.glw011.ffnn.gui.support;

import java.util.Properties;

/** Lets tests in other packages build package-private helpers. */
public final class TestAccess {
    private TestAccess() {}

    public static Messages messages(Properties p, String appName) {
        return new Messages(p, appName);
    }
}
