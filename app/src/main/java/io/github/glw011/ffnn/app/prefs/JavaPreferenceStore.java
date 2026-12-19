package io.github.glw011.ffnn.app.prefs;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/** {@link PreferenceStore} backed by {@link java.util.prefs.Preferences} (per user, per OS). */
public final class JavaPreferenceStore implements PreferenceStore {
    private final Preferences node;

    public JavaPreferenceStore(Preferences node) {
        this.node = node;
    }

    /** The preferences node for an app id, e.g. {@code io/github/glw011/ffnn/bean-machine}. */
    public static JavaPreferenceStore forApp(String appId) {
        return new JavaPreferenceStore(Preferences.userRoot().node("io/github/glw011/ffnn/" + appId));
    }

    @Override public String get(String key) { return node.get(key, null); }

    @Override
    public void put(String key, String value) {
        node.put(key, value);
        flush();
    }

    @Override
    public void remove(String key) {
        node.remove(key);
        flush();
    }

    private void flush() {
        try {
            node.flush();
        } catch (BackingStoreException e) {
            // preferences are a convenience; losing one write is not worth interrupting the user
        }
    }
}
