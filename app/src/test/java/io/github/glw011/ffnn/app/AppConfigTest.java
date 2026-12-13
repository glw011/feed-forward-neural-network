package io.github.glw011.ffnn.app;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

class AppConfigTest {

    @Test
    void loadsIdentityFromClasspath() {
        AppConfig config = AppConfig.get();
        assertThat(config.name()).isNotBlank();
        assertThat(config.id()).matches("[a-z0-9-]+");
        assertThat(config.version()).isNotBlank();
        assertThat(AppConfig.get()).isSameAs(config);
    }

    @Test
    void missingKeyFailsWithClearMessage() {
        Properties props = new Properties();
        props.setProperty("app.name", "Test");
        props.setProperty("app.version", "1.0");
        assertThatThrownBy(() -> AppConfig.from(props))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.id");
    }

    @Test
    void invalidIdIsRejected() {
        assertThatThrownBy(() -> new AppConfig("Name", "Has Spaces", "1.0"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("app.id");
    }

    /** The app name must only be defined in app.properties so renaming is a one-file change. */
    @Test
    void appNameIsNotHardCodedInMainSources() throws IOException {
        String name = AppConfig.get().name();
        Path root = Path.of("").toAbsolutePath().getParent(); // tests run from the module directory
        List<Path> offenders;
        try (Stream<Path> files = Files.walk(root)) {
            offenders = files
                    .filter(p -> p.toString().contains("src" + java.io.File.separator + "main"))
                    .filter(Files::isRegularFile)
                    .filter(p -> !p.getFileName().toString().equals("app.properties"))
                    .filter(p -> !p.toString().contains(java.io.File.separator + "build" + java.io.File.separator))
                    .filter(p -> contains(p, name))
                    .toList();
        }
        assertThat(offenders).as("files hard-coding the app name '%s'", name).isEmpty();
    }

    private static boolean contains(Path file, String text) {
        try {
            return new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains(text);
        } catch (IOException e) {
            return false;
        }
    }
}
