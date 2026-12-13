package io.github.glw011.ffnn.gui.nav;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JPanel;

import org.junit.jupiter.api.Test;

class NavigatorTest {
    final List<String> log = new ArrayList<>();

    class FakeScreen implements Screen {
        final String id;
        final JPanel panel = new JPanel();
        boolean allowLeave = true;

        FakeScreen(String id) { this.id = id; }
        @Override public String id() { return id; }
        @Override public JComponent component() { return panel; }
        @Override public void onShow() { log.add("show " + id); }
        @Override public void onHide() { log.add("hide " + id); }
        @Override public boolean canLeave() { log.add("ask " + id); return allowLeave; }
    }

    @Test
    void showsScreensAndRespectsCanLeave() {
        Navigator nav = new Navigator();
        FakeScreen home = new FakeScreen("home"), hub = new FakeScreen("hub");
        nav.register(home);
        nav.register(hub);
        List<String> changes = new ArrayList<>();
        nav.addListener(s -> changes.add(s.id()));

        assertThat(nav.show("home")).isTrue();
        assertThat(nav.show("hub")).isTrue();
        assertThat(log).containsExactly("show home", "ask home", "hide home", "show hub");

        log.clear();
        hub.allowLeave = false;
        assertThat(nav.show("home")).isFalse();
        assertThat(nav.current()).isSameAs(hub);
        assertThat(log).containsExactly("ask hub");
        assertThat(nav.canClose()).isFalse();

        hub.allowLeave = true;
        assertThat(nav.show("hub")).isTrue();
        assertThat(changes).containsExactly("home", "hub");
        assertThat(nav.canClose()).isTrue();
    }
}
