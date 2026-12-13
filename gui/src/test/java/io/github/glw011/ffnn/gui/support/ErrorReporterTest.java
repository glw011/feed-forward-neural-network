package io.github.glw011.ffnn.gui.support;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Properties;

import org.junit.jupiter.api.Test;

class ErrorReporterTest {
    @Test
    void textSaysWhatHappenedWhatToDoAndWhereTheLogIs() {
        Properties p = new Properties();
        p.setProperty("error.logged", "Details in {0}");
        ErrorReporter r = new ErrorReporter(new Messages(p, "X"), Path.of("ws", "logs"));
        String text = r.dialogText("Couldn't save.", "Try again.", true);
        assertThat(text).isEqualTo("Couldn't save.\n\nTry again.\n\nDetails in " + Path.of("ws", "logs"));
        assertThat(r.dialogText("A.", "B.", false)).isEqualTo("A.\n\nB.");
    }
}
