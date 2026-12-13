package io.github.glw011.ffnn.gui.support;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.logging.Logger;

import io.github.glw011.ffnn.app.AppConfig;

/**
 * All text the student sees, from {@code messages.properties} (UTF-8). {@code {app}} is replaced by
 * the app name from {@code app.properties}; {@code {0}}, {@code {1}}, ... by arguments. (Plain
 * replacement, not {@code MessageFormat}, so apostrophes need no escaping.)
 */
public final class Messages {
    private static final Logger LOG = Logger.getLogger(Messages.class.getName());
    static final String RESOURCE = "/io/github/glw011/ffnn/gui/messages.properties";

    private final Properties text;
    private final String appName;

    Messages(Properties text, String appName) {
        this.text = text;
        this.appName = appName;
    }

    public static Messages load(AppConfig config) {
        Properties p = new Properties();
        try (InputStream in = Messages.class.getResourceAsStream(RESOURCE)) {
            if (in == null) throw new IOException(RESOURCE + " is missing");
            p.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return new Messages(p, config.name());
    }

    /** The text for {@code key}; a missing key shows the key itself and logs a warning. */
    public String get(String key, Object... args) {
        String value = text.getProperty(key);
        if (value == null) {
            LOG.warning(() -> "Missing message key: " + key);
            return key;
        }
        value = value.replace("{app}", appName);
        for (int i = 0; i < args.length; i++) value = value.replace("{" + i + "}", String.valueOf(args[i]));
        return value;
    }

    public boolean has(String key) {
        return text.containsKey(key);
    }

    public String appName() {
        return appName;
    }
}
