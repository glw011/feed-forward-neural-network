package io.github.glw011.ffnn.app.prefs;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.prefs.Preferences;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.prefs.AppPreferences.FontSize;
import io.github.glw011.ffnn.app.prefs.AppPreferences.Key;
import io.github.glw011.ffnn.app.prefs.AppPreferences.Theme;
import io.github.glw011.ffnn.app.prefs.AppPreferences.WindowBounds;

class AppPreferencesTest {
    private final AppPreferences prefs = new AppPreferences(new MemoryPreferenceStore());

    @Test
    void defaults() {
        assertThat(prefs.advancedMode()).isFalse();
        assertThat(prefs.autoAppendResults()).isTrue();
        assertThat(prefs.theme()).isEqualTo(Theme.LIGHT);
        assertThat(prefs.fontSize()).isEqualTo(FontSize.NORMAL);
        assertThat(prefs.workspacePath()).isEmpty();
        assertThat(prefs.recentNetworks()).isEmpty();
        assertThat(prefs.windowBounds()).isEmpty();
        assertThat(prefs.lastNetwork()).isEmpty();
    }

    @Test
    void storesValuesAndNotifiesOnlyOnRealChanges() {
        List<Key> events = new ArrayList<>();
        prefs.addListener(events::add);
        prefs.setAdvancedMode(true);
        prefs.setAdvancedMode(true);   // no change, no event
        prefs.setTheme(Theme.DARK);
        prefs.setFontSize(FontSize.LARGE);
        prefs.setAutoAppendResults(false);
        prefs.setWorkspacePath(Path.of("/tmp/ws"));
        prefs.setWindowBounds(new WindowBounds(1, 2, 1280, 720));

        assertThat(prefs.advancedMode()).isTrue();
        assertThat(prefs.theme()).isEqualTo(Theme.DARK);
        assertThat(prefs.fontSize()).isEqualTo(FontSize.LARGE);
        assertThat(prefs.autoAppendResults()).isFalse();
        assertThat(prefs.workspacePath()).contains(Path.of("/tmp/ws").toAbsolutePath());
        assertThat(prefs.windowBounds()).contains(new WindowBounds(1, 2, 1280, 720));
        assertThat(events).containsExactly(Key.ADVANCED_MODE, Key.THEME, Key.FONT_SIZE, Key.AUTO_APPEND_RESULTS,
                Key.WORKSPACE, Key.WINDOW_BOUNDS);

        prefs.setWorkspacePath(null);
        assertThat(prefs.workspacePath()).isEmpty();
    }

    @Test
    void recentNetworksAreMostRecentFirstUniqueAndCapped() {
        for (String n : List.of("a", "b", "c", "d", "e", "f")) prefs.addRecentNetwork(n);
        assertThat(prefs.recentNetworks()).containsExactly("f", "e", "d", "c", "b");
        prefs.addRecentNetwork("C");
        assertThat(prefs.recentNetworks()).containsExactly("C", "f", "e", "d", "b");
        prefs.setLastNetwork("C");
        prefs.renameRecentNetwork("c", "Charlie");
        assertThat(prefs.recentNetworks()).startsWith("Charlie");
        assertThat(prefs.lastNetwork()).contains("Charlie");
        prefs.removeRecentNetwork("charlie");
        assertThat(prefs.recentNetworks()).containsExactly("f", "e", "d", "b");
    }

    @Test
    void corruptValuesFallBackToDefaults() {
        MemoryPreferenceStore store = new MemoryPreferenceStore();
        store.put("theme", "PURPLE");
        store.put("windowBounds", "1,2,x");
        AppPreferences p = new AppPreferences(store);
        assertThat(p.theme()).isEqualTo(Theme.LIGHT);
        assertThat(p.windowBounds()).isEmpty();
    }

    @Test
    void javaPreferenceStoreRoundTrips() throws Exception {
        Preferences node = Preferences.userRoot().node("io/github/glw011/ffnn/test-" + System.nanoTime());
        try {
            AppPreferences p = new AppPreferences(new JavaPreferenceStore(node));
            p.setAdvancedMode(true);
            assertThat(new AppPreferences(new JavaPreferenceStore(node)).advancedMode()).isTrue();
        } finally {
            node.removeNode();
        }
    }
}
