package io.github.glw011.ffnn.app.prefs;

/** Key/value storage behind {@link AppPreferences}, so tests can use memory instead of the real preferences. */
public interface PreferenceStore {
    String get(String key);

    void put(String key, String value);

    void remove(String key);
}
