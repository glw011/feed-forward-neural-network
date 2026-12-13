package io.github.glw011.ffnn.gui.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Properties;

import org.junit.jupiter.api.Test;

import io.github.glw011.ffnn.app.AppConfig;

class MessagesTest {
    @Test
    void substitutesAppNameAndArguments() {
        Properties p = new Properties();
        p.setProperty("greet", "Hi from {app}, {0} has {1} layers. Don't worry.");
        Messages m = new Messages(p, "Test App");
        assertThat(m.get("greet", "Net", 3)).isEqualTo("Hi from Test App, Net has 3 layers. Don't worry.");
    }

    @Test
    void missingKeyShowsTheKey() {
        Messages m = new Messages(new Properties(), "X");
        assertThat(m.get("no.such.key")).isEqualTo("no.such.key");
        assertThat(m.has("no.such.key")).isFalse();
    }

    @Test
    void bundledFileLoadsAndUsesTheConfiguredName() {
        Messages m = Messages.load(AppConfig.get());
        assertThat(m.get("home.welcome")).isEqualTo("Welcome to " + AppConfig.get().name());
        assertThat(m.get("unsaved.message", "My Net")).startsWith("\"My Net\" has changes");
    }
}
