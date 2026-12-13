package io.github.glw011.ffnn.app.prefs;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Settings the app remembers between sessions. Listeners are told which {@link Key} changed so screens
 * can react (for example, showing advanced controls when Advanced mode is switched on).
 */
public final class AppPreferences {

    public enum Key { ADVANCED_MODE, THEME, FONT_SIZE, WORKSPACE, RECENT_NETWORKS, WINDOW_BOUNDS, LAST_NETWORK, AUTO_APPEND_RESULTS }

    public enum Theme { LIGHT, DARK }

    public enum FontSize { NORMAL, LARGE }

    /** Saved window position and size. */
    public record WindowBounds(int x, int y, int width, int height) {}

    public static final int MAX_RECENT = 5;
    private static final String RECENT_SEPARATOR = "\n";

    private final PreferenceStore store;
    private final List<Consumer<Key>> listeners = new CopyOnWriteArrayList<>();

    public AppPreferences(PreferenceStore store) {
        this.store = Objects.requireNonNull(store);
    }

    public void addListener(Consumer<Key> listener) { listeners.add(listener); }
    public void removeListener(Consumer<Key> listener) { listeners.remove(listener); }

    // --- Advanced mode (FR-15), default off
    public boolean advancedMode() { return Boolean.parseBoolean(store.get("advancedMode")); }
    public void setAdvancedMode(boolean on) { set(Key.ADVANCED_MODE, "advancedMode", String.valueOf(on)); }

    // --- Results log auto-append (FR-60), default on
    public boolean autoAppendResults() {
        String v = store.get("autoAppendResults");
        return v == null || Boolean.parseBoolean(v);
    }
    public void setAutoAppendResults(boolean on) { set(Key.AUTO_APPEND_RESULTS, "autoAppendResults", String.valueOf(on)); }

    // --- Appearance (FR-95)
    public Theme theme() { return parseEnum(Theme.class, store.get("theme"), Theme.LIGHT); }
    public void setTheme(Theme theme) { set(Key.THEME, "theme", theme.name()); }

    public FontSize fontSize() { return parseEnum(FontSize.class, store.get("fontSize"), FontSize.NORMAL); }
    public void setFontSize(FontSize size) { set(Key.FONT_SIZE, "fontSize", size.name()); }

    // --- Workspace location (null/empty = default location)
    public Optional<Path> workspacePath() {
        String v = store.get("workspace");
        return v == null || v.isBlank() ? Optional.empty() : Optional.of(Path.of(v));
    }
    public void setWorkspacePath(Path path) {
        if (path == null) remove(Key.WORKSPACE, "workspace");
        else set(Key.WORKSPACE, "workspace", path.toAbsolutePath().toString());
    }

    // --- Recently opened networks, most recent first (FR-10)
    public List<String> recentNetworks() {
        String v = store.get("recentNetworks");
        if (v == null || v.isEmpty()) return List.of();
        return List.copyOf(Arrays.asList(v.split(RECENT_SEPARATOR)));
    }

    /** Moves {@code name} to the front of the recent list (keeping at most {@value #MAX_RECENT}). */
    public void addRecentNetwork(String name) {
        List<String> list = new ArrayList<>(recentNetworks());
        list.removeIf(n -> n.equalsIgnoreCase(name));
        list.add(0, name);
        saveRecent(list.subList(0, Math.min(MAX_RECENT, list.size())));
    }

    public void removeRecentNetwork(String name) {
        List<String> list = new ArrayList<>(recentNetworks());
        if (list.removeIf(n -> n.equalsIgnoreCase(name))) saveRecent(list);
    }

    /** Updates the recent list after a network is renamed. */
    public void renameRecentNetwork(String oldName, String newName) {
        List<String> list = new ArrayList<>(recentNetworks());
        list.replaceAll(n -> n.equalsIgnoreCase(oldName) ? newName : n);
        saveRecent(list);
        lastNetwork().filter(n -> n.equalsIgnoreCase(oldName)).ifPresent(n -> setLastNetwork(newName));
    }

    private void saveRecent(List<String> list) {
        set(Key.RECENT_NETWORKS, "recentNetworks", String.join(RECENT_SEPARATOR, list));
    }

    // --- Window bounds and last opened network (UX-7)
    public Optional<WindowBounds> windowBounds() {
        String v = store.get("windowBounds");
        if (v == null) return Optional.empty();
        try {
            int[] p = Arrays.stream(v.split(",")).mapToInt(Integer::parseInt).toArray();
            return p.length == 4 ? Optional.of(new WindowBounds(p[0], p[1], p[2], p[3])) : Optional.empty();
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
    public void setWindowBounds(WindowBounds b) {
        set(Key.WINDOW_BOUNDS, "windowBounds", b.x() + "," + b.y() + "," + b.width() + "," + b.height());
    }

    public Optional<String> lastNetwork() { return Optional.ofNullable(store.get("lastNetwork")); }
    public void setLastNetwork(String name) {
        if (name == null) remove(Key.LAST_NETWORK, "lastNetwork");
        else set(Key.LAST_NETWORK, "lastNetwork", name);
    }

    private void set(Key key, String storeKey, String value) {
        if (Objects.equals(store.get(storeKey), value)) return;
        store.put(storeKey, value);
        fire(key);
    }

    private void remove(Key key, String storeKey) {
        if (store.get(storeKey) == null) return;
        store.remove(storeKey);
        fire(key);
    }

    private void fire(Key key) {
        for (Consumer<Key> l : listeners) l.accept(key);
    }

    private static <E extends Enum<E>> E parseEnum(Class<E> type, String value, E fallback) {
        if (value == null) return fallback;
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
