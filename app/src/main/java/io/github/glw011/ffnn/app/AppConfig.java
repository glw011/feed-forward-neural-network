package io.github.glw011.ffnn.app;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.Properties;
import java.util.regex.Pattern;

/**
 * The app's identity (name, id, version), read from the {@code app.properties} classpath resource.
 * This is the only place the app's name is defined; everything user-visible reads it from here.
 *
 * @param name    display name, e.g. shown in the window title
 * @param id      machine-friendly id used for folders, preferences, and installers
 * @param version app version
 */
public record AppConfig(String name, String id, String version) {

    /** Classpath location of the identity file. */
    public static final String RESOURCE = "/app.properties";

    private static final Pattern ID_PATTERN = Pattern.compile("[a-z0-9]+(-[a-z0-9]+)*");

    private static volatile AppConfig instance;

    public AppConfig {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(version, "version");
        if (!ID_PATTERN.matcher(id).matches()) {
            throw new IllegalArgumentException(
                    "app.id must use lowercase letters, digits, and single dashes, but was '" + id + "'");
        }
    }

    /** Returns the app's identity, loading it from {@value #RESOURCE} on first use. */
    public static AppConfig get() {
        AppConfig result = instance;
        if (result == null) {
            synchronized (AppConfig.class) {
                result = instance;
                if (result == null) {
                    instance = result = load();
                }
            }
        }
        return result;
    }

    static AppConfig load() {
        try (InputStream in = AppConfig.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException("Missing classpath resource " + RESOURCE);
            }
            Properties props = new Properties();
            props.load(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8));
            return from(props);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not read " + RESOURCE, e);
        }
    }

    /** Builds a config from properties, failing with a clear message if a key is missing or blank. */
    public static AppConfig from(Properties props) {
        return new AppConfig(require(props, "app.name"), require(props, "app.id"), require(props, "app.version"));
    }

    private static String require(Properties props, String key) {
        String value = props.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("app.properties is missing a value for '" + key + "'");
        }
        return value.strip();
    }
}
